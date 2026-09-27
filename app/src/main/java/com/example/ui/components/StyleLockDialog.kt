package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.domain.model.VideoVisualStyle
import com.example.engine.StyleLockEngine
import com.example.ui.theme.*

/**
 * StyleLockDialog:
 * Lets creators choose a master aesthetic and lock color grading, lens characteristics,
 * film grain, lighting grammar, and contrast curves across all scene generations.
 */
@Composable
fun StyleLockDialog(
    currentStyle: VideoVisualStyle,
    onDismiss: () -> Unit,
    onStyleSelected: (VideoVisualStyle) -> Unit
) {
    val styleEngine = remember { StyleLockEngine() }
    val supportedStyles = listOf(
        VideoVisualStyle.CINEMATIC,
        VideoVisualStyle.REALISTIC,
        VideoVisualStyle.ANIME,
        VideoVisualStyle.ANIMATION_3D,
        VideoVisualStyle.DOCUMENTARY,
        VideoVisualStyle.CYBERPUNK,
        VideoVisualStyle.FANTASY,
        VideoVisualStyle.HORROR,
        VideoVisualStyle.PRODUCT_COMMERCIAL,
        VideoVisualStyle.GAMING
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBackground,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.85f)
                .padding(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Visual Style Lock", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("Lock palette, lens, grain & lighting grammar", color = NeonCyan, fontSize = 11.sp)
                        }
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White.copy(alpha = 0.7f))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(supportedStyles) { style ->
                        val isSelected = style == currentStyle
                        val config = styleEngine.getStyleConfig(style)

                        Card(
                            onClick = {
                                onStyleSelected(style)
                                onDismiss()
                            },
                            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelected) NeonCyan else Color.White.copy(alpha = 0.08f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = style.displayName,
                                        color = if (isSelected) NeonCyan else Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )

                                    if (isSelected) {
                                        Surface(
                                            color = NeonCyan.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Icon(Icons.Default.Lock, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(11.dp))
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text("LOCKED", color = NeonCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Palette: ${config.colorPalette}", color = AmberGold, fontSize = 10.sp)
                                Text("Lenses: ${config.lensStyle}", color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp)
                                Text("Grain: ${config.filmGrain}", color = Color.White.copy(alpha = 0.65f), fontSize = 10.sp)
                                Text("Lighting: ${config.lighting}", color = ElectricBlue, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
