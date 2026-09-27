package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.ActiveTransitionConfig
import com.example.engine.ProTransitionEngine
import com.example.engine.TransitionCategory
import com.example.engine.TransitionDirection

private val ObsidianBg = Color(0xFF0D0D11)
private val ObsidianCard = Color(0xFF16161D)
private val NeonCyan = Color(0xFF00E5FF)
private val AmberGold = Color(0xFFFFB300)
private val CyberPurple = Color(0xFF9D4EDD)
private val EmeraldGreen = Color(0xFF00E676)

@Composable
fun TransitionStudioScreen(
    onBack: () -> Unit,
    onApplyTransition: (ActiveTransitionConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val engine = remember { ProTransitionEngine(context) }

    var selectedCategory by remember { mutableStateOf(TransitionCategory.CINEMATIC) }
    var selectedTransitionId by remember { mutableStateOf("cin_dissolve") }
    var durationMs by remember { mutableLongStateOf(800L) }
    var direction by remember { mutableStateOf(TransitionDirection.LEFT) }
    var intensity by remember { mutableFloatStateOf(1.0f) }
    var motionBlur by remember { mutableFloatStateOf(0.5f) }

    val currentTransition = remember(selectedTransitionId) {
        engine.getTransitionById(selectedTransitionId)
    }

    // Animation progress preview loop
    val animProgress = remember { Animatable(0f) }
    LaunchedEffect(selectedTransitionId) {
        animProgress.snapTo(0f)
        animProgress.animateTo(
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            )
        )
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
                        imageVector = Icons.Default.Transform,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Transition Studio Pro",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Film burns, light leaks, whip pans & 3D flips between clips",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp
                )
            }
        }

        // Live Animated Junction Transition Preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF07070B))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val canvasW = size.width
                val canvasH = size.height
                val progress = animProgress.value // 0.0 to 1.0

                // Clip A (Cyan tone)
                val clipABrush = Brush.linearGradient(listOf(Color(0xFF005577), Color(0xFF001122)))
                // Clip B (Amber tone)
                val clipBBrush = Brush.linearGradient(listOf(Color(0xFF774400), Color(0xFF221100)))

                // Render transition effect dynamically
                when (selectedTransitionId) {
                    "cin_dissolve", "cin_lens_blur" -> {
                        drawRect(brush = clipABrush, size = Size(canvasW, canvasH))
                        drawRect(brush = clipBBrush, size = Size(canvasW, canvasH), alpha = progress)
                    }
                    "cin_film_burn", "cin_light_leak" -> {
                        drawRect(brush = if (progress < 0.5f) clipABrush else clipBBrush, size = Size(canvasW, canvasH))
                        val flareAlpha = (1f - kotlin.math.abs(progress - 0.5f) * 2f).coerceIn(0f, 1f)
                        drawCircle(
                            brush = Brush.radialGradient(listOf(AmberGold, Color.Transparent)),
                            radius = canvasW * 0.7f,
                            center = Offset(progress * canvasW, canvasH / 2f),
                            alpha = flareAlpha
                        )
                    }
                    "mot_slide_push", "mot_whip_pan" -> {
                        val splitX = progress * canvasW
                        drawRect(brush = clipABrush, topLeft = Offset(splitX, 0f), size = Size(canvasW - splitX, canvasH))
                        drawRect(brush = clipBBrush, topLeft = Offset(0f, 0f), size = Size(splitX, canvasH))
                    }
                    "cre_3d_flip", "cre_circle_wipe" -> {
                        drawRect(brush = clipABrush, size = Size(canvasW, canvasH))
                        val radius = progress * canvasW * 0.8f
                        drawCircle(
                            brush = clipBBrush,
                            radius = radius,
                            center = Offset(canvasW / 2f, canvasH / 2f)
                        )
                    }
                    else -> {
                        drawRect(brush = clipABrush, size = Size(canvasW, canvasH))
                        drawRect(brush = clipBBrush, size = Size(canvasW, canvasH), alpha = progress)
                    }
                }

                // Center transition cut line marker
                drawLine(
                    color = NeonCyan.copy(alpha = 0.6f),
                    start = Offset(canvasW / 2f, 0f),
                    end = Offset(canvasW / 2f, canvasH),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Current selection name
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianCard.copy(alpha = 0.85f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${currentTransition.name} (${durationMs}ms)",
                    color = NeonCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Categories
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(TransitionCategory.values()) { cat ->
                val isSel = selectedCategory == cat
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSel) NeonCyan else ObsidianCard)
                        .border(1.dp, if (isSel) NeonCyan else Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = cat.displayName,
                        color = if (isSel) Color.Black else Color.White,
                        fontSize = 11.sp,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        // Transitions List for selected category
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val filtered = ProTransitionEngine.ALL_TRANSITIONS.filter { it.category == selectedCategory }
            items(filtered) { trans ->
                val isSelected = selectedTransitionId == trans.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) NeonCyan.copy(alpha = 0.15f) else ObsidianCard)
                        .border(1.dp, if (isSelected) NeonCyan else Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                        .clickable {
                            selectedTransitionId = trans.id
                            durationMs = trans.defaultDurationMs
                            direction = trans.defaultDirection
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(trans.name, color = if (isSelected) NeonCyan else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(trans.description, color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
                    }
                    if (isSelected) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Duration Slider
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
                        Text("Transition Duration:", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Text("${durationMs}ms", color = NeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = durationMs.toFloat(),
                        onValueChange = { durationMs = it.toLong() },
                        valueRange = 200f..2500f,
                        colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonCyan),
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
                onClick = {
                    val active = ActiveTransitionConfig(
                        transitionId = selectedTransitionId,
                        durationMs = durationMs,
                        direction = direction,
                        intensity = intensity,
                        motionBlurAmount = motionBlur
                    )
                    onApplyTransition(active)
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Apply Transition to Cut", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}
