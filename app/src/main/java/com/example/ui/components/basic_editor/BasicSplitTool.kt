package com.example.ui.components.basic_editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.BasicClipModel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CharcoalSurfaceVariant
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.RadiantPink
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.UUID

@Composable
fun BasicSplitTool(
    clip: BasicClipModel,
    currentPlayheadMs: Long,
    onSplitConfirmed: (partA: BasicClipModel, partB: BasicClipModel) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipTimelineStart = clip.timelineStartMs
    val clipTimelineEnd = clipTimelineStart + clip.trimmedDurationMs

    val isPlayheadInsideClip = currentPlayheadMs > clipTimelineStart && currentPlayheadMs < clipTimelineEnd

    // Relative offset within the clip taking playback speed into account
    val relativeMsFromStart = ((currentPlayheadMs - clipTimelineStart) * clip.speed).toLong()
    val absoluteSplitPointInSource = clip.trimStartMs + relativeMsFromStart

    val partADuration = (absoluteSplitPointInSource - clip.trimStartMs).coerceAtLeast(100L)
    val partBDuration = (clip.trimEndMs - absoluteSplitPointInSource).coerceAtLeast(100L)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("basic_split_tool_panel"),
        color = CharcoalSurface,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.linearGradient(listOf(RadiantPink, ElectricBlue))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.CallSplit,
                        contentDescription = "Split Clip",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = "Precise Split at Playhead",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Divides clip without re-encoding original video",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            // Split metrics box
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CharcoalSurfaceVariant)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isPlayheadInsideClip) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Part 1 (Left Clip)", color = TextMuted, fontSize = 11.sp)
                            Text(
                                "${formatTimeMs(clip.trimStartMs)} → ${formatTimeMs(absoluteSplitPointInSource)} (${formatDurationSeconds(partADuration)})",
                                color = ElectricBlue,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Part 2 (Right Clip)", color = TextMuted, fontSize = 11.sp)
                            Text(
                                "${formatTimeMs(absoluteSplitPointInSource)} → ${formatTimeMs(clip.trimEndMs)} (${formatDurationSeconds(partBDuration)})",
                                color = RadiantPink,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Text(
                        text = "Playhead position: ${formatTimeMs(currentPlayheadMs)}",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = RadiantPink, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Move timeline playhead inside '${clip.title}' to split.",
                            color = RadiantPink,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("split_cancel_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel", tint = TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cancel", color = TextSecondary, fontSize = 13.sp)
                }

                Button(
                    onClick = {
                        if (isPlayheadInsideClip) {
                            val partA = clip.copy(
                                id = UUID.randomUUID().toString().take(8),
                                title = "${clip.title} (Part 1)",
                                trimEndMs = absoluteSplitPointInSource
                            )
                            val partB = clip.copy(
                                id = UUID.randomUUID().toString().take(8),
                                title = "${clip.title} (Part 2)",
                                trimStartMs = absoluteSplitPointInSource,
                                timelineStartMs = clipTimelineStart + partA.trimmedDurationMs
                            )
                            onSplitConfirmed(partA, partB)
                        }
                    },
                    enabled = isPlayheadInsideClip,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("split_apply_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RadiantPink,
                        disabledContainerColor = Color.DarkGray
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = "Split", tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Split Clip", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}
