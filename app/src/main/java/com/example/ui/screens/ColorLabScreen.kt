package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.ColorLabEngine
import com.example.engine.ColorLabGradeConfig
import com.example.engine.HollywoodLutEngine

private val ObsidianBg = Color(0xFF0D0D11)
private val ObsidianCard = Color(0xFF16161D)
private val NeonCyan = Color(0xFF00E5FF)
private val AmberGold = Color(0xFFFFB300)
private val EmeraldGreen = Color(0xFF00E676)
private val CyberPurple = Color(0xFF9D4EDD)

enum class ColorControlTab(val title: String) {
    PRESETS("LUT & Presets"),
    LIGHT("Exposure & Tone"),
    COLOR("Color & Temp"),
    DETAIL("Detail & Film")
}

@Composable
fun ColorLabScreen(
    videoUri: String,
    onBack: () -> Unit,
    onApplyColorGrade: (ColorLabGradeConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colorLabEngine = remember { ColorLabEngine(context) }

    var config by remember { mutableStateOf(ColorLabGradeConfig()) }
    var selectedTab by remember { mutableStateOf(ColorControlTab.PRESETS) }
    var isHoldingToCompare by remember { mutableStateOf(false) }

    // Clipboard for copy/paste adjustments
    var copiedConfig by remember { mutableStateOf<ColorLabGradeConfig?>(null) }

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
                        imageVector = Icons.Default.Palette,
                        contentDescription = null,
                        tint = AmberGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Color Lab Pro",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "3D LUTs, Curves, Tone Wheels & Film Emulations",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp
                )
            }

            // Copy adjustments
            IconButton(onClick = {
                copiedConfig = config
                Toast.makeText(context, "Color adjustments copied!", Toast.LENGTH_SHORT).show()
            }) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = Color.White)
            }

            // Paste adjustments
            IconButton(
                onClick = {
                    copiedConfig?.let {
                        config = it
                        Toast.makeText(context, "Color adjustments pasted!", Toast.LENGTH_SHORT).show()
                    }
                },
                enabled = copiedConfig != null
            ) {
                Icon(
                    Icons.Default.ContentPaste,
                    contentDescription = "Paste",
                    tint = if (copiedConfig != null) NeonCyan else Color.White.copy(alpha = 0.3f)
                )
            }

            // Reset
            IconButton(onClick = { config = ColorLabGradeConfig() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Reset", tint = Color.White)
            }
        }

        // Real-time Visual Preview with Before/After Compare touch
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF08080C))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            isHoldingToCompare = true
                            tryAwaitRelease()
                            isHoldingToCompare = false
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = if (isHoldingToCompare) Color.White.copy(alpha = 0.4f) else AmberGold,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = if (isHoldingToCompare) "ORIGINAL UNGRADED (HOLD)" else "ACTIVE COLOR GRADE: ${config.lutName}",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Press & hold preview to inspect before/after comparison",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 10.sp
                )
            }

            // Before/After badge
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianBg.copy(alpha = 0.8f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (isHoldingToCompare) "Original" else "Graded",
                    color = if (isHoldingToCompare) Color.White else AmberGold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Navigation Tabs
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ColorControlTab.values()) { tab ->
                val isSel = selectedTab == tab
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSel) AmberGold else ObsidianCard)
                        .border(1.dp, if (isSel) AmberGold else Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                        .clickable { selectedTab = tab }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = tab.title,
                        color = if (isSel) Color.Black else Color.White,
                        fontSize = 11.sp,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        // Controls List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedTab) {
                ColorControlTab.PRESETS -> {
                    item {
                        Text("Hollywood & Vintage LUT Presets", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ColorLabEngine.DEFAULT_PRESETS) { preset ->
                                val isSelected = config.lutName == preset.name
                                Column(
                                    modifier = Modifier
                                        .width(130.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) AmberGold.copy(alpha = 0.2f) else ObsidianCard)
                                        .border(1.dp, if (isSelected) AmberGold else Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                                        .clickable {
                                            config = preset.config.copy(lutName = preset.name)
                                        }
                                        .padding(10.dp)
                                ) {
                                    Text(preset.name, color = if (isSelected) AmberGold else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(preset.description, color = Color.White.copy(alpha = 0.5f), fontSize = 9.sp, maxLines = 2)
                                }
                            }
                        }
                    }
                    item {
                        ColorSliderItem("LUT Intensity", config.lutIntensity, 0f, 1f) { config = config.copy(lutIntensity = it) }
                    }
                }

                ColorControlTab.LIGHT -> {
                    item { ColorSliderItem("Exposure", config.exposure, -1f, 1f) { config = config.copy(exposure = it) } }
                    item { ColorSliderItem("Contrast", config.contrast, 0.5f, 2.0f) { config = config.copy(contrast = it) } }
                    item { ColorSliderItem("Highlights", config.highlights, -1f, 1f) { config = config.copy(highlights = it) } }
                    item { ColorSliderItem("Shadows", config.shadows, -1f, 1f) { config = config.copy(shadows = it) } }
                    item { ColorSliderItem("Whites", config.whites, -1f, 1f) { config = config.copy(whites = it) } }
                    item { ColorSliderItem("Blacks", config.blacks, -1f, 1f) { config = config.copy(blacks = it) } }
                }

                ColorControlTab.COLOR -> {
                    item { ColorSliderItem("Temperature (Cool / Warm)", config.temperature, -1f, 1f) { config = config.copy(temperature = it) } }
                    item { ColorSliderItem("Tint (Green / Magenta)", config.tint, -1f, 1f) { config = config.copy(tint = it) } }
                    item { ColorSliderItem("Saturation", config.saturation, 0f, 2.0f) { config = config.copy(saturation = it) } }
                    item { ColorSliderItem("Vibrance", config.vibrance, -1f, 1f) { config = config.copy(vibrance = it) } }
                    item { ColorSliderItem("Fade (Lifted Shadows)", config.fade, 0f, 1f) { config = config.copy(fade = it) } }
                }

                ColorControlTab.DETAIL -> {
                    item { ColorSliderItem("Sharpen", config.sharpen, 0f, 1f) { config = config.copy(sharpen = it) } }
                    item { ColorSliderItem("Clarity", config.clarity, 0f, 1f) { config = config.copy(clarity = it) } }
                    item { ColorSliderItem("Vignette", config.vignette, 0f, 1f) { config = config.copy(vignette = it) } }
                    item { ColorSliderItem("Film Grain (35mm)", config.grain, 0f, 1f) { config = config.copy(grain = it) } }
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
                onClick = { onApplyColorGrade(config) },
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Apply Color Grade to Video", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun ColorSliderItem(
    title: String,
    value: Float,
    min: Float,
    max: Float,
    onValueChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianCard)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            Text(String.format("%.2f", value), color = AmberGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = min..max,
            colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
