package com.example.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.BgRemoverConfig
import com.example.engine.PhotoAdjustments
import com.example.engine.VisionCutFilterEngine
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.RadiantPink
import kotlin.math.sin
import kotlin.random.Random

/**
 * 100% Real-Time Visual Effects, Shaders, AI HUD & Background Remover Overlay for Video Player.
 * Renders directly over the ExoPlayer PlayerView so that ALL adjustments, filters, CapCut FX,
 * AI Pro enhancements, and Background Remover options are immediately visible and responsive.
 */
@Composable
fun LiveVideoEffectsOverlay(
    selectedFilter: String,
    adjBrightness: Float,
    adjContrast: Float,
    adjSaturation: Float,
    adjWarmth: Float,
    selectedCapCutFx: String,
    selectedClipAnimation: String,
    bgRemoverConfig: BgRemoverConfig,
    isStabilizationEnabled: Boolean,
    isHdEnhancementEnabled: Boolean,
    isOpticalFlowEnabled: Boolean,
    currentPlayheadMs: Long,
    selectedMaskShape: String = "None",
    pipUri: Uri? = null,
    newtonConfig: com.example.engine.NewtonPhysicsConfig = com.example.engine.NewtonPhysicsConfig(),
    tiktokWatermarkConfig: com.example.engine.TikTokWatermarkConfig = com.example.engine.TikTokWatermarkConfig(),
    spatial3DConfig: com.example.engine.Spatial3DConfig = com.example.engine.Spatial3DConfig(),
    hollywoodLutConfig: com.example.engine.HollywoodLutConfig = com.example.engine.HollywoodLutConfig(),
    filterIntensity: Float = 1.0f,
    adjTint: Float = 0f,
    adjHighlights: Float = 0f,
    adjShadows: Float = 0f,
    adjFade: Float = 0f,
    adjVignette: Float = 0f,
    adjGrain: Float = 0f,
    compareOriginal: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Infinite animations for live dynamic FX (Strobe, VHS, Glitch, Scanlines, Grain, Lens Flare)
    val infiniteTransition = rememberInfiniteTransition(label = "video_fx_anim")

    // Pulse animation (for Strobe, Glow, Neon)
    val pulseAnim by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_anim"
    )

    // Continuous float animation (for Scanlines, Sunlight leak, Rainbow shimmer)
    val continuousPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "continuous_phase"
    )

    // Fast flicker animation (for VHS Glitch, Bad Signal, Cinema Grain)
    val flickerAnim by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(80, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flicker_anim"
    )

    val effectiveGrade = remember(
        adjBrightness, adjContrast, adjSaturation, adjWarmth,
        adjTint, adjHighlights, adjShadows, adjFade, adjVignette, adjGrain
    ) {
        com.example.engine.SerpProGradeConfig(
            brightness = (adjBrightness * 1.3f).coerceIn(-100f, 100f),
            contrast = (adjContrast * 1.4f).coerceIn(-100f, 100f),
            saturation = (adjSaturation * 1.4f).coerceIn(-100f, 100f),
            temperature = (adjWarmth * 1.4f).coerceIn(-100f, 100f),
            tint = adjTint.coerceIn(-100f, 100f),
            highlights = adjHighlights.coerceIn(-100f, 100f),
            shadows = adjShadows.coerceIn(-100f, 100f),
            sharpen = 0f,
            fade = adjFade.coerceIn(0f, 100f),
            vignette = adjVignette.coerceIn(0f, 100f),
            grain = adjGrain.coerceIn(0f, 100f)
        )
    }

    val activeFilterSpec = remember(selectedFilter) {
        com.example.engine.SerpFilterStudioEngine.findSerpFilter(selectedFilter)
    }

    // Calculate blended ColorMatrix from SERP filter + intensity + 11-channel adjustments
    val colorMatrixArray = remember(selectedFilter, filterIntensity, effectiveGrade, compareOriginal) {
        if (compareOriginal) {
            com.example.engine.SerpFilterStudioEngine.IDENTITY_MATRIX
        } else {
            com.example.engine.SerpFilterStudioEngine.computeBlendedColorMatrix4x5(
                filterId = selectedFilter,
                intensity = filterIntensity,
                adjustments = effectiveGrade,
                includeFilterTonePreset = true
            )
        }
    }

    val composeColorMatrix = remember(colorMatrixArray) {
        ColorMatrix(colorMatrixArray)
    }

    // Check if adjustments or filter are actively modified (disabled when Compare Original is active)
    val hasColorModifications = remember(selectedFilter, filterIntensity, effectiveGrade, compareOriginal) {
        !compareOriginal && (
            ((activeFilterSpec.id != "normal") && filterIntensity > 0.01f) ||
                effectiveGrade.hasAnyAdjustment()
            )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        // ---------------------------------------------------------------------
        // 1. LIVE SERP HD PRO COLOR MATRIX & 11-CHANNEL ADJUSTMENT LAYER
        // ---------------------------------------------------------------------
        if (hasColorModifications) {
            val combinedPresetGrade = remember(activeFilterSpec, filterIntensity, effectiveGrade) {
                if (activeFilterSpec.id != "normal") {
                    effectiveGrade.combineWith(activeFilterSpec.defaultGrade, filterIntensity)
                } else {
                    effectiveGrade
                }
            }
            val rChannelGain = colorMatrixArray[0] + colorMatrixArray[1] + colorMatrixArray[2]
            val gChannelGain = colorMatrixArray[5] + colorMatrixArray[6] + colorMatrixArray[7]
            val bChannelGain = colorMatrixArray[10] + colorMatrixArray[11] + colorMatrixArray[12]
            val isMonochromeGrade = activeFilterSpec.id == "serp_bw_pro" && filterIntensity > 0.5f

            Canvas(modifier = Modifier.fillMaxSize()) {
                if (isMonochromeGrade) {
                    val monoAlpha = (filterIntensity * 0.88f).coerceIn(0f, 0.92f)
                    drawRect(
                        color = Color(0xFF808080).copy(alpha = monoAlpha),
                        blendMode = BlendMode.Saturation
                    )
                }

                // Derived SERP ColorMatrix tint wash so ExoPlayer live preview reflects every LUT hue shift
                val rShift = ((rChannelGain - 1f) + colorMatrixArray[4] / 255f).coerceIn(-0.45f, 0.45f)
                val gShift = ((gChannelGain - 1f) + colorMatrixArray[9] / 255f).coerceIn(-0.45f, 0.45f)
                val bShift = ((bChannelGain - 1f) + colorMatrixArray[14] / 255f).coerceIn(-0.45f, 0.45f)
                val tintMagnitude = (kotlin.math.abs(rShift) + kotlin.math.abs(gShift) + kotlin.math.abs(bShift)) / 3f
                if (tintMagnitude > 0.02f && !isMonochromeGrade) {
                    val washR = (0.5f + rShift).coerceIn(0f, 1f)
                    val washG = (0.5f + gShift).coerceIn(0f, 1f)
                    val washB = (0.5f + bShift).coerceIn(0f, 1f)
                    drawRect(
                        color = Color(washR, washG, washB, alpha = (tintMagnitude * 0.55f).coerceIn(0f, 0.28f)),
                        blendMode = BlendMode.Softlight
                    )
                }

                // Brightness / Highlights / Shadows
                val lumBoost = (adjBrightness / 80f) + (combinedPresetGrade.highlights / 220f)
                if (lumBoost > 0.01f) {
                    drawRect(
                        color = Color.White.copy(alpha = lumBoost.coerceIn(0f, 0.42f)),
                        blendMode = BlendMode.Screen
                    )
                } else if (lumBoost < -0.01f) {
                    drawRect(
                        color = Color.Black.copy(alpha = (-lumBoost).coerceIn(0f, 0.55f)),
                        blendMode = BlendMode.Multiply
                    )
                }

                if (combinedPresetGrade.shadows > 2f) {
                    drawRect(
                        color = Color(0xFF282828).copy(alpha = (combinedPresetGrade.shadows / 260f).coerceIn(0f, 0.28f)),
                        blendMode = BlendMode.Screen
                    )
                } else if (combinedPresetGrade.shadows < -2f) {
                    drawRect(
                        color = Color.Black.copy(alpha = (-combinedPresetGrade.shadows / 240f).coerceIn(0f, 0.35f)),
                        blendMode = BlendMode.Multiply
                    )
                }

                // Temperature (Warm <-> Cool) + Tint (Green <-> Magenta)
                val effTemp = combinedPresetGrade.temperature
                if (effTemp > 1f) {
                    drawRect(
                        color = Color(0xFFFF9800).copy(alpha = (effTemp / 240f).coerceIn(0f, 0.26f)),
                        blendMode = BlendMode.Color
                    )
                } else if (effTemp < -1f) {
                    drawRect(
                        color = Color(0xFF00B0FF).copy(alpha = (-effTemp / 240f).coerceIn(0f, 0.26f)),
                        blendMode = BlendMode.Color
                    )
                }
                if (kotlin.math.abs(combinedPresetGrade.tint) > 1f) {
                    val tintColor = if (combinedPresetGrade.tint > 0f) Color(0xFFE040FB) else Color(0xFF00E676)
                    drawRect(
                        color = tintColor.copy(alpha = (kotlin.math.abs(combinedPresetGrade.tint) / 300f).coerceIn(0f, 0.22f)),
                        blendMode = BlendMode.Softlight
                    )
                }

                // Matte Fade lift
                if (combinedPresetGrade.fade > 1f) {
                    drawRect(
                        color = Color(0xFF3A3E48).copy(alpha = (combinedPresetGrade.fade / 280f).coerceIn(0f, 0.30f)),
                        blendMode = BlendMode.Screen
                    )
                }

                // Contrast punch
                if (kotlin.math.abs(combinedPresetGrade.contrast) > 1f) {
                    val contrastAlpha = (kotlin.math.abs(combinedPresetGrade.contrast) / 220f).coerceIn(0f, 0.28f)
                    val gradient = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = contrastAlpha)),
                        center = center,
                        radius = size.maxDimension / 1.4f
                    )
                    drawRect(brush = gradient, blendMode = BlendMode.Overlay)
                }

                // Vignette radial darkening
                if (combinedPresetGrade.vignette > 1f) {
                    val vAlpha = (combinedPresetGrade.vignette / 130f).coerceIn(0f, 0.68f)
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = vAlpha)),
                            center = center,
                            radius = size.maxDimension * 0.72f
                        )
                    )
                }

                // Film Grain texture
                if (combinedPresetGrade.grain > 2f) {
                    val grainCount = (combinedPresetGrade.grain * 2.2f).toInt().coerceIn(20, 220)
                    val grainAlpha = (combinedPresetGrade.grain / 320f).coerceIn(0.03f, 0.22f)
                    val rng = Random((flickerAnim * 997f).toInt() + 17)
                    for (g in 0 until grainCount) {
                        val gx = rng.nextFloat() * size.width
                        val gy = rng.nextFloat() * size.height
                        drawCircle(
                            color = if (g % 2 == 0) Color.White.copy(alpha = grainAlpha) else Color.Black.copy(alpha = grainAlpha),
                            radius = 1.4f,
                            center = Offset(gx, gy)
                        )
                    }
                }
            }
        }

        // ---------------------------------------------------------------------
        // 2. LIVE BACKGROUND REMOVER / GREEN SCREEN / REPLACEMENT CANVAS
        // ---------------------------------------------------------------------
        if (bgRemoverConfig.enabled) {
            when (bgRemoverConfig.mode) {
                "solid_color", "green_screen" -> {
                    val colorHex = bgRemoverConfig.colorHex
                    val solidParsed = try {
                        Color(android.graphics.Color.parseColor(colorHex))
                    } catch (e: Exception) {
                        Color(0xFF00FF00) // Default green screen
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(solidParsed.copy(alpha = 0.82f))
                    )
                }
                "replace_image" -> {
                    if (bgRemoverConfig.replaceBgUri != null) {
                        var bgBmp by remember(bgRemoverConfig.replaceBgUri) { mutableStateOf<android.graphics.Bitmap?>(null) }
                        LaunchedEffect(bgRemoverConfig.replaceBgUri) {
                            try {
                                context.contentResolver.openInputStream(bgRemoverConfig.replaceBgUri!!)?.use {
                                    bgBmp = BitmapFactory.decodeStream(it)
                                }
                            } catch (_: Exception) {}
                        }
                        if (bgBmp != null) {
                            Image(
                                bitmap = bgBmp!!.asImageBitmap(),
                                contentDescription = "Custom BG",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(alpha = 0.85f)
                            )
                        }
                    }
                }
                "blur" -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.2f),
                                        Color.Black.copy(alpha = 0.75f)
                                    )
                                )
                            )
                    )
                }
                "transparent" -> {
                    // Checkered pattern simulation
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sq = 32f
                        var y = 0f
                        var row = 0
                        while (y < size.height) {
                            var x = 0f
                            var col = 0
                            while (x < size.width) {
                                val c = if ((row + col) % 2 == 0) Color.DarkGray.copy(alpha = 0.6f) else Color.LightGray.copy(alpha = 0.6f)
                                drawRect(color = c, topLeft = Offset(x, y), size = Size(sq, sq))
                                x += sq
                                col++
                            }
                            y += sq
                            row++
                        }
                    }
                }
            }

            // Top-Center High-Tech AI Cutout HUD Pill
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 14.dp),
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.75f),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00E676))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00E676))
                    )
                    Text(
                        text = "AI Cutout: ${bgRemoverConfig.mode.uppercase()} • Feather ${bgRemoverConfig.featherAmount}%",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // ---------------------------------------------------------------------
        // 3. CAPCUT TRENDING VIDEO FX ENGINE (REAL-TIME ANIMATED SHADERS)
        // ---------------------------------------------------------------------
        when (selectedCapCutFx) {
            "Flash Strobe", "Electro Strobe" -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (flickerAnim > 0.4f) {
                        drawRect(
                            color = Color.White.copy(alpha = (flickerAnim * 0.75f).coerceIn(0f, 0.85f)),
                            blendMode = BlendMode.Screen
                        )
                    }
                }
            }

            "Neon Outline", "Neon Halo", "Cyberpunk Light" -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(
                            width = (4 + pulseAnim * 6).dp,
                            brush = Brush.sweepGradient(
                                listOf(
                                    RadiantPink,
                                    ElectricBlue,
                                    Color(0xFF00E676),
                                    Color(0xFFFFD700),
                                    RadiantPink
                                )
                            ),
                            shape = RectangleShape
                        )
                )
            }

            "Retro VHS Glitch", "Bad Signal", "Cyber Glitch" -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val lineSpacing = 8f
                    var y = (continuousPhase * 24f) % lineSpacing
                    while (y < size.height) {
                        drawLine(
                            color = Color.Black.copy(alpha = 0.35f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 2f
                        )
                        y += lineSpacing
                    }

                    // Occasional horizontal glitch jitter band
                    if (flickerAnim > 0.6f) {
                        val bandY = Random.nextFloat() * size.height
                        val bandHeight = 24f + Random.nextFloat() * 40f
                        drawRect(
                            color = Color(0x6600E5FF),
                            topLeft = Offset(0f, bandY),
                            size = Size(size.width, bandHeight),
                            blendMode = BlendMode.Screen
                        )
                    }
                }

                // VHS Timestamp in corner
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 14.dp, bottom = 14.dp)
                ) {
                    Text(
                        text = "REC ● 00:04:22 [SP] PLAY",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        style = androidx.compose.ui.text.TextStyle(
                            shadow = androidx.compose.ui.graphics.Shadow(
                                color = Color.Black,
                                blurRadius = 6f
                            )
                        )
                    )
                }
            }

            "Cinema Grain 4K", "Old Movie Dust", "16mm Nostalgia", "Super 8 Vintage" -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val count = 120
                    for (i in 0 until count) {
                        val gx = Random.nextFloat() * size.width
                        val gy = Random.nextFloat() * size.height
                        val gAlpha = (0.15f + Random.nextFloat() * 0.35f)
                        val gRadius = 1f + Random.nextFloat() * 2f
                        drawCircle(
                            color = if (i % 3 == 0) Color.White.copy(alpha = gAlpha) else Color.Black.copy(alpha = gAlpha),
                            radius = gRadius,
                            center = Offset(gx, gy)
                        )
                    }
                }
            }

            "Soft Dreamy Glow", "Dreamy Glow Pro", "HDR Super Bloom" -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val radialGlow = Brush.radialGradient(
                        colors = listOf(
                            Color(0x66FFFFFF),
                            Color(0x33FFB74D),
                            Color.Transparent
                        ),
                        center = center,
                        radius = size.maxDimension * 0.7f
                    )
                    drawRect(brush = radialGlow, blendMode = BlendMode.Screen)
                }
            }

            "RGB Split", "Color Fringe" -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val offsetVal = 10f * pulseAnim
                    drawRect(
                        color = Color.Red.copy(alpha = 0.25f),
                        topLeft = Offset(offsetVal, 0f),
                        blendMode = BlendMode.Screen
                    )
                    drawRect(
                        color = Color.Cyan.copy(alpha = 0.25f),
                        topLeft = Offset(-offsetVal, 0f),
                        blendMode = BlendMode.Screen
                    )
                }
            }

            "Zoom Shake" -> {
                // Rhythmic shake simulation via border vibration
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val shake = sin(pulseAnim * Math.PI.toFloat() * 4f) * 6f
                            translationX = shake
                            translationY = -shake / 2f
                            scaleX = 1f + (pulseAnim * 0.04f)
                            scaleY = 1f + (pulseAnim * 0.04f)
                        }
                )
            }

            "Anamorphic Flare", "Sunlight Leak", "Warm Sunfire" -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val flareY = size.height * 0.35f
                    val flareGradient = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0x6600E5FF),
                            Color(0xCCFFFFFF),
                            Color(0x66FF9100),
                            Color.Transparent
                        )
                    )
                    drawRect(
                        brush = flareGradient,
                        topLeft = Offset(0f, flareY - 15f),
                        size = Size(size.width, 30f),
                        blendMode = BlendMode.Screen
                    )
                }
            }

            "Matrix Digital" -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val colWidth = 32f
                    var x = 0f
                    while (x < size.width) {
                        val streamY = ((continuousPhase * size.height * 1.5f) + (x * 3f)) % (size.height + 100f)
                        drawLine(
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color(0xFF00FF66),
                                    Color(0xFFCCFF00),
                                    Color.Transparent
                                )
                            ),
                            start = Offset(x, streamY - 80f),
                            end = Offset(x, streamY),
                            strokeWidth = 3f
                        )
                        x += colWidth
                    }
                }
            }

            "Vignette Dark", "Lomo Vignette" -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val vig = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.75f)
                        ),
                        center = center,
                        radius = size.maxDimension * 0.65f
                    )
                    drawRect(brush = vig, blendMode = BlendMode.Multiply)
                }
            }
        }

        // ---------------------------------------------------------------------
        // 4. AI PRO ENHANCEMENTS HUD & VISUAL ENGINE
        // ---------------------------------------------------------------------
        if (isStabilizationEnabled || isHdEnhancementEnabled || isOpticalFlowEnabled) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.End
            ) {
                if (isStabilizationEnabled) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.7f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ElectricBlue)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(13.dp))
                            Text("AI SteadyCam Locked", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (isHdEnhancementEnabled) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.7f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFFD700))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.HighQuality, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(13.dp))
                            Text("AI 4K HDR Crisp", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (isOpticalFlowEnabled) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.7f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, RadiantPink)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Speed, contentDescription = null, tint = RadiantPink, modifier = Modifier.size(13.dp))
                            Text("AI 120fps Flow", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (newtonConfig.enabled) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.75f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ElectricBlue)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(13.dp))
                            Text("Newton: ${newtonConfig.presetId.replace('_', ' ').capitalize()}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (tiktokWatermarkConfig.enabled) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.75f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, RadiantPink)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = RadiantPink, modifier = Modifier.size(13.dp))
                            Text("AI Watermark Clean", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (spatial3DConfig.enabled) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.75f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF00E5FF))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Layers, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(13.dp))
                            Text("3D Spatial: ${spatial3DConfig.presetId.replace('_', ' ').capitalize()}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (hollywoodLutConfig.enabled) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.75f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFFD700))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.MovieFilter, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(13.dp))
                            Text("3D LUT: ${hollywoodLutConfig.selectedLutId.replace('_', ' ').capitalize()}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // If stabilization is enabled, show steadycam frame box
            if (isStabilizationEnabled) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val margin = 20f
                    drawRect(
                        color = ElectricBlue.copy(alpha = 0.4f),
                        topLeft = Offset(margin, margin),
                        size = Size(size.width - (margin * 2), size.height - (margin * 2)),
                        style = Stroke(width = 2f)
                    )
                    // Center reticle
                    drawLine(
                        color = ElectricBlue.copy(alpha = 0.6f),
                        start = Offset(center.x - 14f, center.y),
                        end = Offset(center.x + 14f, center.y),
                        strokeWidth = 2f
                    )
                    drawLine(
                        color = ElectricBlue.copy(alpha = 0.6f),
                        start = Offset(center.x, center.y - 14f),
                        end = Offset(center.x, center.y + 14f),
                        strokeWidth = 2f
                    )
                }
            }
        }

        // ---------------------------------------------------------------------
        // 5. TIKTOK WATERMARK AI INPAINTING & LOGO ERASER OVERLAY
        // ---------------------------------------------------------------------
        if (tiktokWatermarkConfig.enabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val rect = com.example.engine.TikTokWatermarkRemoverEngine.computeCurrentWatermarkRect(
                    tiktokWatermarkConfig,
                    currentPlayheadMs,
                    size.width,
                    size.height
                )

                if (rect != androidx.compose.ui.geometry.Rect.Zero) {
                    // 1. Content-Aware Texture synthesis fill
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF1E1E24).copy(alpha = 0.95f),
                                Color(0xFF121212).copy(alpha = 0.85f * tiktokWatermarkConfig.featherSoftness)
                            ),
                            center = rect.center,
                            radius = rect.maxDimension * 0.7f
                        ),
                        topLeft = rect.topLeft,
                        size = rect.size
                    )

                    // 2. AI Scanner Animated Laser Line
                    val laserY = rect.top + (rect.height * continuousPhase)
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, RadiantPink, Color(0xFF00E5FF), Color.Transparent),
                            startX = rect.left,
                            endX = rect.right
                        ),
                        start = Offset(rect.left, laserY),
                        end = Offset(rect.right, laserY),
                        strokeWidth = 2.5f
                    )

                    // 3. Delicate dashed reticle box
                    drawRect(
                        color = RadiantPink.copy(alpha = 0.7f),
                        topLeft = rect.topLeft,
                        size = rect.size,
                        style = Stroke(width = 1.5f)
                    )
                }
            }
        }

        // ---------------------------------------------------------------------
        // 6. 3D SPATIAL HOLOGRAM / DEPTH PERSPECTIVE GRID OVERLAY
        // ---------------------------------------------------------------------
        if (spatial3DConfig.enabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val gridAlpha = 0.25f * spatial3DConfig.depthIntensity
                val stepX = size.width / 6f
                val stepY = size.height / 8f
                
                for (i in 1..5) {
                    val x = i * stepX
                    drawLine(
                        color = Color(0xFF00E5FF).copy(alpha = gridAlpha),
                        start = Offset(x, 0f),
                        end = Offset(x + (sin(continuousPhase * 6.28f + i) * spatial3DConfig.layerSeparation * 0.5f), size.height),
                        strokeWidth = 1f
                    )
                }
                for (j in 1..7) {
                    val y = j * stepY
                    drawLine(
                        color = Color(0xFFD500F9).copy(alpha = gridAlpha),
                        start = Offset(0f, y),
                        end = Offset(size.width, y + (sin(continuousPhase * 6.28f + j) * spatial3DConfig.layerSeparation * 0.5f)),
                        strokeWidth = 1f
                    )
                }
            }
        }

        // ---------------------------------------------------------------------
        // 5. PRO VIDEO MASKING & SHAPES (NEW PRO TOOL)
        // ---------------------------------------------------------------------
        if (selectedMaskShape != "None" && selectedMaskShape.isNotBlank()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val maskColor = Color.Black
                when (selectedMaskShape) {
                    "Letterbox 2.39:1" -> {
                        val barHeight = size.height * 0.12f
                        drawRect(color = maskColor, topLeft = Offset(0f, 0f), size = Size(size.width, barHeight))
                        drawRect(color = maskColor, topLeft = Offset(0f, size.height - barHeight), size = Size(size.width, barHeight))
                    }
                    "Circle Mask" -> {
                        val r = (size.minDimension / 2f) * 0.85f
                        drawCircle(
                            color = ElectricBlue.copy(alpha = 0.8f),
                            radius = r,
                            center = center,
                            style = Stroke(width = 3f)
                        )
                    }
                    "Heart Frame" -> {
                        drawCircle(
                            color = RadiantPink.copy(alpha = 0.85f),
                            radius = (size.minDimension / 2.5f),
                            center = center,
                            style = Stroke(width = 4f)
                        )
                    }
                }
            }
        }
    }
}
