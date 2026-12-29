package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.*

private val cyanAccent = Color(0xFF00E5FF)
private val goldAccent = Color(0xFFFFD700)
private val orangeAccent = Color(0xFFFF9100)
private val purpleAccent = Color(0xFFD500F9)

data class CapCutToolItem(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val activeBadge: String? = null,
    val accentColor: Color = Color.White
)

/**
 * Unified dark StoryForge Top Bar with:
 * - Back button (48dp target)
 * - Visible ellipsized project name
 * - Resolution & FPS selector pill
 * - Undo, Redo, Save, optional AI Director action (restrained cyan, no loud promotional styling)
 * - Export button
 * Adapts cleanly between single-row (wide/landscape >= 560dp) and two-row (compact phone 360–412dp).
 */
@Composable
fun CapCutTopBar(
    fileName: String,
    selectedResolution: String,
    selectedFps: Int,
    canUndo: Boolean,
    canRedo: Boolean,
    onBackClick: () -> Unit,
    onUndoClick: () -> Unit,
    onRedoClick: () -> Unit,
    onResolutionClick: () -> Unit,
    onExportClick: () -> Unit,
    onSaveProjectClick: () -> Unit,
    onAiDirectorClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val displayTitle = remember(fileName) {
        fileName.trim()
            .substringBeforeLast(".")
            .ifBlank { "Untitled Project" }
    }
    val restrainedCyan = CyanGlow

    Surface(
        color = ObsidianBackground,
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWide = maxWidth >= 560.dp

                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier.testTag("capcut_top_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Text(
                            text = displayTitle,
                            color = TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 6.dp)
                                .testTag("capcut_project_title")
                        )

                        ResolutionSelectorPill(
                            selectedResolution = selectedResolution,
                            selectedFps = selectedFps,
                            accent = restrainedCyan,
                            onClick = onResolutionClick
                        )

                        if (onAiDirectorClick != null) {
                            AiDirectorTopAction(
                                accent = restrainedCyan,
                                compact = false,
                                onClick = onAiDirectorClick
                            )
                        }

                        IconButton(
                            onClick = onUndoClick,
                            enabled = canUndo,
                            modifier = Modifier.testTag("capcut_undo_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo",
                                tint = if (canUndo) TextPrimary else TextMuted.copy(alpha = 0.4f),
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        IconButton(
                            onClick = onRedoClick,
                            enabled = canRedo,
                            modifier = Modifier.testTag("capcut_redo_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Redo",
                                tint = if (canRedo) TextPrimary else TextMuted.copy(alpha = 0.4f),
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        IconButton(
                            onClick = onSaveProjectClick,
                            modifier = Modifier.testTag("capcut_save_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = "Save Project (.vcp)",
                                tint = restrainedCyan,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Button(
                            onClick = onExportClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 36.dp)
                                .testTag("capcut_export_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = restrainedCyan,
                                contentColor = ObsidianBackground
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = "Export Video",
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Export",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Row 1: Back + Project Name + Export
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = onBackClick,
                                modifier = Modifier.testTag("capcut_top_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Text(
                                text = displayTitle,
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp)
                                    .testTag("capcut_project_title")
                            )

                            Button(
                                onClick = onExportClick,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 34.dp)
                                    .testTag("capcut_export_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = restrainedCyan,
                                    contentColor = ObsidianBackground
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowUpward,
                                    contentDescription = "Export Video",
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Export",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        // Row 2: Resolution selector + Undo / Redo / Save / AI Director (scrollable fallback)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CharcoalSurface.copy(alpha = 0.65f))
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ResolutionSelectorPill(
                                    selectedResolution = selectedResolution,
                                    selectedFps = selectedFps,
                                    accent = restrainedCyan,
                                    onClick = onResolutionClick
                                )

                                if (onAiDirectorClick != null) {
                                    AiDirectorTopAction(
                                        accent = restrainedCyan,
                                        compact = true,
                                        onClick = onAiDirectorClick
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = onUndoClick,
                                    enabled = canUndo,
                                    modifier = Modifier.testTag("capcut_undo_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = "Undo",
                                        tint = if (canUndo) TextPrimary else TextMuted.copy(alpha = 0.4f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                IconButton(
                                    onClick = onRedoClick,
                                    enabled = canRedo,
                                    modifier = Modifier.testTag("capcut_redo_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Redo,
                                        contentDescription = "Redo",
                                        tint = if (canRedo) TextPrimary else TextMuted.copy(alpha = 0.4f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                IconButton(
                                    onClick = onSaveProjectClick,
                                    modifier = Modifier.testTag("capcut_save_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Save,
                                        contentDescription = "Save Project (.vcp)",
                                        tint = restrainedCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = GlassBorder)
        }
    }
}

@Composable
private fun ResolutionSelectorPill(
    selectedResolution: String,
    selectedFps: Int,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = CharcoalSurfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("capcut_resolution_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = selectedResolution,
                color = TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "•",
                color = TextMuted,
                fontSize = 10.sp,
                maxLines = 1
            )
            Text(
                text = "${selectedFps}fps",
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Resolution Options",
                tint = TextSecondary,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun AiDirectorTopAction(
    accent: Color,
    compact: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = CharcoalSurfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("capcut_ai_director_btn")
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = "AI Tools",
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (compact) "AI" else "AI Director",
                color = TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * CapCut Resolution & Export Settings Dialog Sheet
 */
@Composable
fun CapCutResolutionDialog(
    selectedResolution: String,
    selectedFps: Int,
    isHdrEnabled: Boolean,
    onResolutionChange: (String) -> Unit,
    onFpsChange: (Int) -> Unit,
    onHdrToggle: (Boolean) -> Unit,
    onExportClick: () -> Unit = {},
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CharcoalSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .imePadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Export Settings",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TextMuted)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Resolution Section
                Text(
                    text = "RESOLUTION",
                    color = TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                val resList = listOf("720p", "1080p", "2K QHD", "4K UHD", "4K HDR")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    resList.forEach { res ->
                        val isSelected = selectedResolution.contains(res, ignoreCase = true)
                        Surface(
                            onClick = { onResolutionChange(res) },
                            modifier = Modifier.width(90.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) ElectricBlue.copy(alpha = 0.2f) else CharcoalSurfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelected) ElectricBlue else GlassBorder
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = res,
                                    color = if (isSelected) ElectricBlue else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Frame Rate Section
                Text(
                    text = "FRAME RATE (PREVIEW — SOURCE FPS EXPORTED)",
                    color = TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(24, 30, 60, 120).forEach { fps ->
                        val isSelected = selectedFps == fps
                        Surface(
                            onClick = { onFpsChange(fps) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) cyanAccent.copy(alpha = 0.2f) else CharcoalSurfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelected) cyanAccent else GlassBorder
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${fps} fps",
                                    color = if (isSelected) cyanAccent else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Smart HDR Toggle (explicitly marked unavailable during export)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CharcoalSurfaceVariant)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Smart HDR / Vivid Tone (Not applied in export)",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "HDR tone-mapping is not enabled in the current Media3 export pipeline",
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    }
                    Switch(
                        checked = false,
                        enabled = false,
                        onCheckedChange = onHdrToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = ElectricBlue,
                            uncheckedThumbColor = TextMuted,
                            uncheckedTrackColor = CharcoalSurface
                        )
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Dynamic 4K Double Quality & File Size Info Card
                val is4k = selectedResolution.contains("4K", ignoreCase = true)
                val is2k = selectedResolution.contains("2K", ignoreCase = true)
                val estimatedSizeMb = when {
                    is4k && selectedFps >= 60 -> "280 MB (2.8x Double+ Master Size)"
                    is4k -> "195 MB (2.2x Double Quality Size)"
                    is2k -> "125 MB (1.5x HD Size)"
                    selectedFps >= 60 -> "95 MB (60fps Smooth)"
                    else -> "65 MB (Standard 1080p)"
                }
                val bitrateText = when {
                    is4k && selectedFps >= 120 -> "120 Mbps • HEVC Ultra Lossless"
                    is4k && selectedFps >= 60 -> "85 Mbps • 4K Master 10-bit"
                    is4k -> "60 Mbps • 4K Ultra HD"
                    is2k -> "35 Mbps • 2K QHD"
                    else -> "15 - 22 Mbps • H.264 AVC"
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (is4k) cyanAccent.copy(alpha = 0.12f) else CharcoalSurfaceVariant,
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (is4k) cyanAccent.copy(alpha = 0.4f) else GlassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(if (is4k) cyanAccent.copy(alpha = 0.25f) else ElectricBlue.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (is4k) Icons.Default.HighQuality else Icons.Default.SdStorage,
                                contentDescription = null,
                                tint = if (is4k) cyanAccent else ElectricBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = if (is4k) "4K Double-Size Ultra HD" else "Estimated File Size",
                                    color = if (is4k) cyanAccent else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (is4k) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = goldAccent.copy(alpha = 0.25f)
                                    ) {
                                        Text("MASTER 4K", color = goldAccent, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                    }
                                }
                            }
                            Text(
                                text = "Est: ~$estimatedSizeMb • $bitrateText",
                                color = TextMuted,
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = {
                        onDismiss()
                        onExportClick()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("dialog_start_export_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cyanAccent,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.IosShare,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export Video & Save to Gallery", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

/**
 * Authentic CapCut Level 1 Main Root Toolbar
 */
@Composable
fun CapCutMainBottomToolbar(
    activeTool: String?,
    onToolSelected: (String) -> Unit,
    tools: List<CapCutToolItem>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianBackground)
            .padding(vertical = 6.dp)
    ) {
        val scrollState = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            tools.forEach { item ->
                val isSelected = activeTool == item.id
                CapCutToolbarIconButton(
                    title = item.title,
                    icon = item.icon,
                    badge = item.activeBadge,
                    isSelected = isSelected,
                    accentColor = item.accentColor,
                    onClick = { onToolSelected(item.id) },
                    modifier = Modifier.testTag("capcut_main_tool_${item.id}")
                )
            }
        }
    }
}

/**
 * Authentic CapCut Level 2 Clip Sub-Toolbar (When "Edit" / Clip is selected)
 */
@Composable
fun CapCutClipSubToolbar(
    onBackToMain: () -> Unit,
    onSplitClick: () -> Unit,
    onSpeedClick: () -> Unit,
    onVolumeClick: () -> Unit,
    onCutoutClick: () -> Unit,
    onVoiceFxClick: () -> Unit,
    onAnimationClick: () -> Unit,
    onCropClick: () -> Unit,
    onReverseClick: () -> Unit,
    onFreezeClick: () -> Unit,
    onAiProClick: () -> Unit,
    onNewtonClick: () -> Unit = {},
    onWatermarkClick: () -> Unit = {},
    onSpatial3DClick: () -> Unit = {},
    onStemSplitterClick: () -> Unit = {},
    onHollywoodLutClick: () -> Unit = {},
    onTrimClick: () -> Unit = {},
    isActiveClipReversed: Boolean = false,
    onTrackClick: () -> Unit = {},
    isTrackingActive: Boolean = false,
    onObjectRemovalClick: () -> Unit = {},
    isObjectRemovalActive: Boolean = false,
    onSmartCutClick: () -> Unit = {},
    isSmartCutActive: Boolean = false,
    onAudioStudioClick: () -> Unit = {},
    isAudioStudioActive: Boolean = false,
    onColorGradingClick: () -> Unit = {},
    isColorGradingActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianBackground)
            .padding(vertical = 6.dp)
    ) {
        val scrollState = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Back to Level 1 Button (CapCut Signature Left Back Arrow in sub-menu)
            IconButton(
                onClick = onBackToMain,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("capcut_clip_back_to_main")
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(CharcoalSurfaceVariant, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Main",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(2.dp))

            // Sub-tools
            CapCutToolbarIconButton("Split", Icons.Default.ContentCut, null, false, RadiantPink, onSplitClick)
            CapCutToolbarIconButton(
                title = "Trim",
                icon = Icons.Default.ContentCut,
                badge = null,
                isSelected = false,
                accentColor = RadiantPink,
                onClick = onTrimClick,
                modifier = Modifier.testTag("capcut_clip_trim_btn")
            )
            CapCutToolbarIconButton("Watermark", Icons.Default.AutoAwesome, "AI", false, RadiantPink, onWatermarkClick)
            CapCutToolbarIconButton("3D Spatial", Icons.Default.Layers, "PRO", false, cyanAccent, onSpatial3DClick)
            CapCutToolbarIconButton("Stem Audio", Icons.Default.GraphicEq, "AI", false, Color(0xFF00E676), onStemSplitterClick)
            CapCutToolbarIconButton("Hollywood", Icons.Default.MovieFilter, "LUT", false, goldAccent, onHollywoodLutClick)
            CapCutToolbarIconButton("Newton's", Icons.Default.GraphicEq, "PRO", false, cyanAccent, onNewtonClick)
            CapCutToolbarIconButton("Speed", Icons.Default.Speed, null, false, ElectricBlue, onSpeedClick)
            CapCutToolbarIconButton("Volume", Icons.Default.VolumeUp, null, false, cyanAccent, onVolumeClick)
            CapCutToolbarIconButton(
                title = "Audio Studio",
                icon = Icons.Default.GraphicEq,
                badge = if (isAudioStudioActive) "DSP" else "PRO",
                isSelected = isAudioStudioActive,
                accentColor = Color(0xFF00E676),
                onClick = onAudioStudioClick,
                modifier = Modifier.testTag("capcut_clip_audio_studio_btn")
            )
            CapCutToolbarIconButton("Cutout", Icons.Default.BlurLinear, null, false, Color(0xFF00E676), onCutoutClick)
            CapCutToolbarIconButton("Voice FX", Icons.Default.Mic, null, false, purpleAccent, onVoiceFxClick)
            CapCutToolbarIconButton("Animation", Icons.Default.Animation, null, false, goldAccent, onAnimationClick)
            CapCutToolbarIconButton("Crop & Rotate", Icons.Default.Crop, null, false, orangeAccent, onCropClick)
            CapCutToolbarIconButton("AI Pro", Icons.Default.AutoAwesome, null, false, Color(0xFF00E5FF), onAiProClick)
            CapCutToolbarIconButton(
                title = "Reverse",
                icon = Icons.Default.SwapHoriz,
                badge = if (isActiveClipReversed) "REV" else null,
                isSelected = isActiveClipReversed,
                accentColor = Color(0xFFFF5252),
                onClick = onReverseClick,
                modifier = Modifier.testTag("capcut_clip_reverse_btn")
            )
            CapCutToolbarIconButton(
                title = "Track",
                icon = Icons.Default.TrackChanges,
                badge = if (isTrackingActive) "TRK" else "PRO",
                isSelected = isTrackingActive,
                accentColor = Color(0xFF00E5FF),
                onClick = onTrackClick,
                modifier = Modifier.testTag("capcut_clip_track_btn")
            )
            CapCutToolbarIconButton(
                title = "Remove",
                icon = Icons.Default.AutoFixHigh,
                badge = if (isObjectRemovalActive) "RMV" else "PRO",
                isSelected = isObjectRemovalActive,
                accentColor = Color(0xFFFF4081),
                onClick = onObjectRemovalClick,
                modifier = Modifier.testTag("capcut_clip_remove_btn")
            )
            CapCutToolbarIconButton(
                title = "Smart Cut",
                icon = Icons.Default.AutoAwesome,
                badge = if (isSmartCutActive) "CUT" else "PRO",
                isSelected = isSmartCutActive,
                accentColor = Color(0xFF00E676),
                onClick = onSmartCutClick,
                modifier = Modifier.testTag("capcut_clip_smart_cut_btn")
            )
            CapCutToolbarIconButton(
                title = "Color",
                icon = Icons.Default.Palette,
                badge = if (isColorGradingActive) "GRD" else "PRO",
                isSelected = isColorGradingActive,
                accentColor = Color(0xFFFFB74D),
                onClick = onColorGradingClick,
                modifier = Modifier.testTag("capcut_clip_color_grading_btn")
            )
            CapCutToolbarIconButton("Freeze", Icons.Default.AcUnit, null, false, cyanAccent, onFreezeClick)
        }
    }
}

/**
 * Single CapCut-Style Minimalist Vertical Icon Button with Label
 */
@Composable
fun CapCutToolbarIconButton(
    title: String,
    icon: ImageVector,
    badge: String?,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .widthIn(min = 58.dp)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp, horizontal = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    if (isSelected) accentColor.copy(alpha = 0.25f)
                    else CharcoalSurfaceVariant
                )
                .border(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) accentColor else GlassBorder,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (isSelected) accentColor else TextPrimary,
                modifier = Modifier.size(20.dp)
            )

            if (!badge.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-2).dp)
                        .background(accentColor, CircleShape)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = badge,
                        color = Color.Black,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = title,
            color = if (isSelected) accentColor else TextSecondary,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}
