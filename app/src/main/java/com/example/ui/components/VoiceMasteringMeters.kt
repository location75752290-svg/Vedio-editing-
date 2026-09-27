package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

/**
 * VoiceMasteringMeters:
 * Visual audio meters for Dialogue, Music, and SFX with broadcast standard monitoring:
 * - Dialogue Target: -1.5 dB True Peak
 * - Ducked Music Target: -15.0 dB
 * - SFX Dynamic Peak: -12.0 dB
 * - Integrated Loudness: -14 LUFS Broadcast Target
 * Actions: AI MIX, AI MASTER, RESET.
 */
@Composable
fun VoiceMasteringMeters(
    isMastered: Boolean = false,
    isDuckingActive: Boolean = true,
    onAiMix: () -> Unit = {},
    onAiMaster: () -> Unit = {},
    onReset: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Subtle pulsating meter animations to simulate active broadcast audio monitoring
    val infiniteTransition = rememberInfiniteTransition(label = "audio_meter")
    val dialoguePulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dialogue_meter"
    )

    val musicPulse by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "music_meter"
    )

    val sfxPulse by infiniteTransition.animateFloat(
        initialValue = 0.60f,
        targetValue = 0.70f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sfx_meter"
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.GraphicEq, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text("AI Audio Mastering & Level Meters", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (isMastered) "MASTERED • -14 LUFS Target • -1.5 dB Peak" else "STANDBY • EBU R128 Broadcast Target",
                            color = if (isMastered) Color(0xFF00E676) else NeonCyan,
                            fontSize = 10.sp
                        )
                    }
                }

                Surface(
                    color = if (isMastered) Color(0xFF00E676).copy(alpha = 0.15f) else NeonCyan.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(4.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (isMastered) Color(0xFF00E676).copy(alpha = 0.5f) else NeonCyan.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = if (isMastered) "COMPLIANT" else "ACTIVE",
                        color = if (isMastered) Color(0xFF00E676) else NeonCyan,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Level Meters: Dialogue, Music, SFX
            LevelMeterBar(label = "Dialogue (Vo)", levelFraction = dialoguePulse, dbLabel = "-1.5 dB", barColor = NeonCyan)
            Spacer(modifier = Modifier.height(6.dp))
            LevelMeterBar(label = "Music (Ducked)", levelFraction = musicPulse, dbLabel = "-15.0 dB", barColor = AmberGold)
            Spacer(modifier = Modifier.height(6.dp))
            LevelMeterBar(label = "SFX (Ambience)", levelFraction = sfxPulse, dbLabel = "-12.0 dB", barColor = CyberPurple)

            Spacer(modifier = Modifier.height(14.dp))

            // Action Buttons: AI MIX, AI MASTER, RESET
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onReset,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White.copy(alpha = 0.7f)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.weight(0.9f)
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Reset", fontSize = 11.sp)
                }

                Button(
                    onClick = onAiMix,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.White),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1.1f)
                ) {
                    Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("AI Mix", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onAiMaster,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1.2f)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("AI Master", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun LevelMeterBar(
    label: String,
    levelFraction: Float,
    dbLabel: String,
    barColor: Color
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)
            Text(dbLabel, color = barColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(3.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(levelFraction.coerceIn(0.05f, 1f))
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            listOf(barColor.copy(alpha = 0.6f), barColor)
                        ),
                        RoundedCornerShape(3.dp)
                    )
            )
        }
    }
}
