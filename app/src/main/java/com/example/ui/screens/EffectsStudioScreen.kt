package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.EffectCategory
import com.example.engine.ProEffectPreset
import com.example.engine.ProEffectsEngine

private val ObsidianBg = Color(0xFF0D0D11)
private val ObsidianCard = Color(0xFF16161D)
private val NeonCyan = Color(0xFF00E5FF)
private val AmberGold = Color(0xFFFFB300)
private val CyberPurple = Color(0xFF9D4EDD)
private val EmeraldGreen = Color(0xFF00E676)
private val RoseRed = Color(0xFFFF1744)

@Composable
fun EffectsStudioScreen(
    videoUri: String,
    onBack: () -> Unit,
    onApplyEffect: (ProEffectPreset, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val engine = remember { ProEffectsEngine(context) }

    var selectedCategory by remember { mutableStateOf(EffectCategory.CINEMATIC) }
    var selectedEffectId by remember { mutableStateOf("cin_grain") }
    var effectIntensity by remember { mutableFloatStateOf(0.8f) }

    val currentEffect = remember(selectedEffectId) {
        ProEffectsEngine.ALL_EFFECTS.firstOrNull { it.id == selectedEffectId } ?: ProEffectsEngine.ALL_EFFECTS.first()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(ObsidianCard)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = null,
                        tint = CyberPurple,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Effects Studio Pro",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "VHS glitch, 35mm grain, lens flare & beauty glows",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp
                )
            }
        }

        // Live Preview Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF08080C))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Grain,
                    contentDescription = null,
                    tint = CyberPurple,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = "${currentEffect.name} (${(effectIntensity * 100).toInt()}%)",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = currentEffect.description,
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 11.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Category Filter
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(EffectCategory.values()) { cat ->
                val isSel = selectedCategory == cat
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSel) CyberPurple else ObsidianCard)
                        .border(1.dp, if (isSel) CyberPurple else Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = cat.displayName,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        // Effects List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val filtered = ProEffectsEngine.ALL_EFFECTS.filter { it.category == selectedCategory }
            items(filtered) { effect ->
                val isSelected = selectedEffectId == effect.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) CyberPurple.copy(alpha = 0.15f) else ObsidianCard)
                        .border(1.dp, if (isSelected) CyberPurple else Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                        .clickable {
                            selectedEffectId = effect.id
                            effectIntensity = effect.intensity
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(effect.name, color = if (isSelected) CyberPurple else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(effect.description, color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
                    }
                    if (isSelected) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = CyberPurple, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Intensity Slider
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianCard)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Effect Intensity:", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Text("${(effectIntensity * 100).toInt()}%", color = CyberPurple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = effectIntensity,
                        onValueChange = { effectIntensity = it },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = CyberPurple, activeTrackColor = CyberPurple),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Apply Button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Button(
                onClick = { onApplyEffect(currentEffect, effectIntensity) },
                colors = ButtonDefaults.buttonColors(containerColor = CyberPurple, contentColor = Color.White),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Apply Effect Layer to Video", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}
