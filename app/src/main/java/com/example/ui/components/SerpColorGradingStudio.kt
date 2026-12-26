package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SerpColorGradingStudio(
    config: ColorGradingConfig,
    onConfigChanged: (ColorGradingConfig) -> Unit,
    onApply: () -> Unit,
    onCancel: () -> Unit
) {
    var activeTab by remember { mutableStateOf(0) } // 0: Basic, 1: Pro, 2: HSL, 3: Wheels & Curves, 4: Presets
    var currentConfig by remember { mutableStateOf(config) }
    var isComparingOriginal by remember { mutableStateOf(false) }

    val presets = remember { ColorGradingPreset.getBuiltinPresets() }

    fun update(transform: ColorGradingConfig.() -> ColorGradingConfig) {
        currentConfig = currentConfig.transform()
        onConfigChanged(currentConfig)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(520.dp)
            .testTag("color_grading_studio_panel"),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("SERP Pro Color Grading", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { },
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("compare_original_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = if (isComparingOriginal) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Text(if (isComparingOriginal) "Showing Original" else "Hold to Compare", fontSize = 12.sp)
                    }

                    IconButton(
                        onClick = {
                            currentConfig = ColorGradingConfig()
                            onConfigChanged(currentConfig)
                        },
                        modifier = Modifier.testTag("reset_grading_btn")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Reset All", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Tabs
            ScrollableTabRow(
                selectedTabIndex = activeTab,
                modifier = Modifier.fillMaxWidth(),
                edgePadding = 0.dp
            ) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Basic") })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Pro & FX") })
                Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("HSL Ranges") })
                Tab(selected = activeTab == 3, onClick = { activeTab = 3 }, text = { Text("Wheels & Curves") })
                Tab(selected = activeTab == 4, onClick = { activeTab = 4 }, text = { Text("Presets") })
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Tab Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                when (activeTab) {
                    0 -> BasicPanel(currentConfig, ::update)
                    1 -> ProAndFxPanel(currentConfig, ::update)
                    2 -> HslPanel(currentConfig, ::update)
                    3 -> WheelsAndCurvesPanel(currentConfig, ::update)
                    4 -> PresetsPanel(currentConfig, presets, ::update)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("color_grading_cancel_btn")
                ) {
                    Text("Cancel")
                }

                Button(
                    onClick = onApply,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("color_grading_apply_btn")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply Grade")
                }
            }
        }
    }
}

@Composable
fun BasicPanel(config: ColorGradingConfig, update: (ColorGradingConfig.() -> ColorGradingConfig) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SliderRow("Exposure", config.exposure, -2.0f, 2.0f, "%.1f EV") { update { copy(exposure = it) } }
        SliderRow("Brightness", config.brightness, -100f, 100f, "%.0f") { update { copy(brightness = it) } }
        SliderRow("Contrast", config.contrast, 0.5f, 2.0f, "%.2fx") { update { copy(contrast = it) } }
        SliderRow("Saturation", config.saturation, 0.0f, 2.0f, "%.2fx") { update { copy(saturation = it) } }
        SliderRow("Temperature", config.temperature, -1.0f, 1.0f, "%.2f") { update { copy(temperature = it) } }
        SliderRow("Tint", config.tint, -1.0f, 1.0f, "%.2f") { update { copy(tint = it) } }
        SliderRow("Highlights", config.highlights, -100f, 100f, "%.0f") { update { copy(highlights = it) } }
        SliderRow("Shadows", config.shadows, -100f, 100f, "%.0f") { update { copy(shadows = it) } }
    }
}

@Composable
fun ProAndFxPanel(config: ColorGradingConfig, update: (ColorGradingConfig.() -> ColorGradingConfig) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SliderRow("Vibrance", config.vibrance, -100f, 100f, "%.0f") { update { copy(vibrance = it) } }
        SliderRow("Gamma", config.gamma, 0.5f, 2.0f, "%.2f") { update { copy(gamma = it) } }
        SliderRow("Gain", config.gain, 0.0f, 2.0f, "%.2f") { update { copy(gain = it) } }
        SliderRow("Lift", config.lift, -1.0f, 1.0f, "%.2f") { update { copy(lift = it) } }
        SliderRow("Vignette", config.vignette, 0f, 100f, "%.0f") { update { copy(vignette = it) } }
        SliderRow("Fade", config.fade, 0f, 100f, "%.0f") { update { copy(fade = it) } }
        SliderRow("Sharpening", config.sharpen, 0f, 100f, "%.0f") { update { copy(sharpen = it) } }
        SliderRow("Film Grain", config.filmGrain, 0f, 100f, "%.0f") { update { copy(filmGrain = it) } }
    }
}

@Composable
fun HslPanel(config: ColorGradingConfig, update: (ColorGradingConfig.() -> ColorGradingConfig) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("8-Range HSL Color Adjustments", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
        config.hslRanges.forEachIndexed { index, range ->
            Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp)).padding(10.dp)) {
                Text(range.rangeName, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.height(4.dp))
                SliderRow("Hue Shift", range.hueShift, -180f, 180f, "%.0f°") { newHue ->
                    val updated = config.hslRanges.toMutableList()
                    updated[index] = range.copy(hueShift = newHue)
                    update { copy(hslRanges = updated) }
                }
                SliderRow("Saturation", range.saturation, -100f, 100f, "%.0f") { newSat ->
                    val updated = config.hslRanges.toMutableList()
                    updated[index] = range.copy(saturation = newSat)
                    update { copy(hslRanges = updated) }
                }
                SliderRow("Lightness", range.lightness, -100f, 100f, "%.0f") { newLight ->
                    val updated = config.hslRanges.toMutableList()
                    updated[index] = range.copy(lightness = newLight)
                    update { copy(hslRanges = updated) }
                }
            }
        }
    }
}

@Composable
fun WheelsAndCurvesPanel(config: ColorGradingConfig, update: (ColorGradingConfig.() -> ColorGradingConfig) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Color Wheels (Shadows)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
        SliderRow("Shadows Red", config.colorWheels.shadows.red, -100f, 100f, "%.0f") { v ->
            update { copy(colorWheels = colorWheels.copy(shadows = colorWheels.shadows.copy(red = v))) }
        }
        SliderRow("Shadows Green", config.colorWheels.shadows.green, -100f, 100f, "%.0f") { v ->
            update { copy(colorWheels = colorWheels.copy(shadows = colorWheels.shadows.copy(green = v))) }
        }
        SliderRow("Shadows Blue", config.colorWheels.shadows.blue, -100f, 100f, "%.0f") { v ->
            update { copy(colorWheels = colorWheels.copy(shadows = colorWheels.shadows.copy(blue = v))) }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text("Color Wheels (Highlights)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
        SliderRow("Highlights Red", config.colorWheels.highlights.red, -100f, 100f, "%.0f") { v ->
            update { copy(colorWheels = colorWheels.copy(highlights = colorWheels.highlights.copy(red = v))) }
        }
        SliderRow("Highlights Green", config.colorWheels.highlights.green, -100f, 100f, "%.0f") { v ->
            update { copy(colorWheels = colorWheels.copy(highlights = colorWheels.highlights.copy(green = v))) }
        }
        SliderRow("Highlights Blue", config.colorWheels.highlights.blue, -100f, 100f, "%.0f") { v ->
            update { copy(colorWheels = colorWheels.copy(highlights = colorWheels.highlights.copy(blue = v))) }
        }
    }
}

@Composable
fun PresetsPanel(
    config: ColorGradingConfig,
    presets: List<ColorGradingPreset>,
    update: (ColorGradingConfig.() -> ColorGradingConfig) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Professional Color Presets", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(presets) { preset ->
                val isSelected = config.selectedPresetName == preset.name
                Surface(
                    modifier = Modifier
                        .width(110.dp)
                        .height(70.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(if (isSelected) 2.dp else 1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                        .clickable {
                            update {
                                copy(
                                    selectedPresetName = preset.name,
                                    exposure = preset.exposure,
                                    brightness = preset.brightness,
                                    contrast = preset.contrast,
                                    saturation = preset.saturation,
                                    temperature = preset.temperature,
                                    tint = preset.tint,
                                    highlights = preset.highlights,
                                    shadows = preset.shadows,
                                    vignette = preset.vignette,
                                    fade = preset.fade,
                                    sharpen = preset.sharpen,
                                    filmGrain = preset.filmGrain
                                )
                            }
                        },
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(preset.name, fontWeight = FontWeight.Medium, fontSize = 13.sp, color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        SliderRow("Preset Intensity", config.presetIntensity, 0.0f, 1.0f, "%.0f%%") {
            update { copy(presetIntensity = it) }
        }
    }
}

@Composable
fun SliderRow(
    label: String,
    value: Float,
    min: Float,
    max: Float,
    format: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(String.format(format, value), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = min..max,
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
        )
    }
}
