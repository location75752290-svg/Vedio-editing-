package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.ColorCurveConfig
import com.example.engine.ColorGradingConfig
import com.example.engine.ColorGradingPreset
import com.example.engine.ColorPoint
import com.example.engine.ColorWheelValues
import com.example.engine.HslRangeAdjust
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SerpColorGradingStudio(
    config: ColorGradingConfig,
    onConfigChanged: (ColorGradingConfig) -> Unit,
    onApply: () -> Unit,
    onCancel: () -> Unit,
    maxPanelHeight: Dp = 420.dp,
    onCompareOriginalChanged: (Boolean) -> Unit = {},
    onResetAll: () -> Unit = {}
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0: Basic, 1: Pro & FX, 2: HSL, 3: Wheels, 4: Curves, 5: Presets
    var currentConfig by remember { mutableStateOf(config) }
    var isComparingOriginal by remember { mutableStateOf(false) }

    // Keep panel synced when switching clips or triggering undo/redo externally.
    LaunchedEffect(config) {
        if (config != currentConfig) {
            currentConfig = config
        }
    }

    // Guarantee compare-original mode never stays stuck on close/dispose.
    DisposableEffect(Unit) {
        onDispose {
            onCompareOriginalChanged(false)
        }
    }

    val presets = remember { ColorGradingPreset.getBuiltinPresets() }

    fun update(transform: ColorGradingConfig.() -> ColorGradingConfig) {
        val next = currentConfig.transform()
        currentConfig = next
        onConfigChanged(next)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 240.dp, max = maxPanelHeight)
            .testTag("color_grading_studio_panel"),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Filled.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "SERP Color Grading",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Genuine Press-and-Hold Compare button (minimum 48dp touch target)
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        isComparingOriginal = true
                                        onCompareOriginalChanged(true)
                                        try {
                                            tryAwaitRelease()
                                        } finally {
                                            isComparingOriginal = false
                                            onCompareOriginalChanged(false)
                                        }
                                    }
                                )
                            }
                            .testTag("compare_original_btn"),
                        color = if (isComparingOriginal) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Filled.Compare,
                                contentDescription = "Hold to compare original",
                                modifier = Modifier.size(16.dp),
                                tint = if (isComparingOriginal) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                }
                            )
                            Text(
                                text = if (isComparingOriginal) "Original" else "Compare",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isComparingOriginal) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                }
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            val reset = ColorGradingConfig()
                            currentConfig = reset
                            onConfigChanged(reset)
                            onResetAll()
                        },
                        modifier = Modifier.testTag("reset_grading_btn")
                    ) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = "Reset All Grading",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Status summary row showing whether any grade is active
            val activeLabel = when {
                isComparingOriginal -> "Previewing Original (release to return)"
                currentConfig.hasActiveGrading() -> "Active grade • Preset: ${currentConfig.selectedPresetName}"
                else -> "Neutral • Adjust any control to grade this clip"
            }
            Text(
                text = activeLabel,
                fontSize = 11.sp,
                color = if (isComparingOriginal) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 6.dp)
            )

            // Tabs
            val tabTitles = listOf("Basic", "Pro & FX", "HSL", "Wheels", "Curves", "Presets")
            ScrollableTabRow(
                selectedTabIndex = activeTab,
                modifier = Modifier.fillMaxWidth(),
                edgePadding = 0.dp,
                containerColor = Color.Transparent
            ) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = activeTab == index,
                        onClick = { activeTab = index },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("grading_tab_${title.lowercase().replace(" ", "_").replace("&", "and")}"),
                        text = {
                            Text(
                                text = title,
                                fontSize = 12.sp,
                                fontWeight = if (activeTab == index) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Scrollable Tab Content (reset to top cleanly when switching tabs)
            val tabScrollState = rememberScrollState()
            LaunchedEffect(activeTab) {
                tabScrollState.scrollTo(0)
            }
            Box(
                modifier = Modifier
                    .weight(1f, fill = true)
                    .fillMaxWidth()
                    .verticalScroll(tabScrollState)
            ) {
                when (activeTab) {
                    0 -> BasicPanel(currentConfig, ::update)
                    1 -> ProAndFxPanel(currentConfig, ::update)
                    2 -> HslPanel(currentConfig, ::update)
                    3 -> WheelsPanel(currentConfig, ::update)
                    4 -> CurvesPanel(currentConfig, ::update)
                    5 -> PresetsPanel(currentConfig, presets, ::update)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        isComparingOriginal = false
                        onCompareOriginalChanged(false)
                        onCancel()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("color_grading_cancel_btn")
                ) {
                    Text("Cancel")
                }

                Button(
                    onClick = {
                        isComparingOriginal = false
                        onCompareOriginalChanged(false)
                        onApply()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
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
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SliderRow("Exposure", config.exposure, -2.0f, 2.0f, "%.2f EV", defaultValue = 0f, testTag = "slider_exposure") {
            update { copy(exposure = it) }
        }
        SliderRow("Brightness", config.brightness, -100f, 100f, "%.0f", defaultValue = 0f, testTag = "slider_brightness") {
            update { copy(brightness = it) }
        }
        SliderRow("Contrast", config.contrast, 0.5f, 2.0f, "%.2fx", defaultValue = 1.0f, testTag = "slider_contrast") {
            update { copy(contrast = it) }
        }
        SliderRow("Saturation", config.saturation, 0.0f, 2.0f, "%.2fx", defaultValue = 1.0f, testTag = "slider_saturation") {
            update { copy(saturation = it) }
        }
        SliderRow("Vibrance", config.vibrance, -100f, 100f, "%.0f", defaultValue = 0f, testTag = "slider_vibrance") {
            update { copy(vibrance = it) }
        }
        SliderRow("Temperature", config.temperature, -1.0f, 1.0f, "%.2f", defaultValue = 0f, testTag = "slider_temperature") {
            update { copy(temperature = it) }
        }
        SliderRow("Tint", config.tint, -1.0f, 1.0f, "%.2f", defaultValue = 0f, testTag = "slider_tint") {
            update { copy(tint = it) }
        }
        SliderRow("Highlights", config.highlights, -100f, 100f, "%.0f", defaultValue = 0f, testTag = "slider_highlights") {
            update { copy(highlights = it) }
        }
        SliderRow("Shadows", config.shadows, -100f, 100f, "%.0f", defaultValue = 0f, testTag = "slider_shadows") {
            update { copy(shadows = it) }
        }
        SliderRow("Whites", config.whites, -100f, 100f, "%.0f", defaultValue = 0f, testTag = "slider_whites") {
            update { copy(whites = it) }
        }
        SliderRow("Blacks", config.blacks, -100f, 100f, "%.0f", defaultValue = 0f, testTag = "slider_blacks") {
            update { copy(blacks = it) }
        }
    }
}

@Composable
fun ProAndFxPanel(config: ColorGradingConfig, update: (ColorGradingConfig.() -> ColorGradingConfig) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SliderRow("Gamma", config.gamma, 0.5f, 2.0f, "%.2f", defaultValue = 1.0f, testTag = "slider_gamma") {
            update { copy(gamma = it) }
        }
        SliderRow("Gain", config.gain, 0.0f, 2.0f, "%.2f", defaultValue = 1.0f, testTag = "slider_gain") {
            update { copy(gain = it) }
        }
        SliderRow("Lift", config.lift, -1.0f, 1.0f, "%.2f", defaultValue = 0f, testTag = "slider_lift") {
            update { copy(lift = it) }
        }
        SliderRow("Global Hue", config.hue, -180f, 180f, "%.0f°", defaultValue = 0f, testTag = "slider_global_hue") {
            update { copy(hue = it) }
        }
        SliderRow("Vignette", config.vignette, 0f, 100f, "%.0f", defaultValue = 0f, testTag = "slider_vignette") {
            update { copy(vignette = it) }
        }
        SliderRow("Fade", config.fade, 0f, 100f, "%.0f", defaultValue = 0f, testTag = "slider_fade") {
            update { copy(fade = it) }
        }
        SliderRow("Sharpen", config.sharpen, 0f, 100f, "%.0f", defaultValue = 0f, testTag = "slider_sharpen") {
            update { copy(sharpen = it) }
        }
        SliderRow("Film Grain", config.filmGrain, 0f, 100f, "%.0f", defaultValue = 0f, testTag = "slider_film_grain") {
            update { copy(filmGrain = it) }
        }
    }
}

@Composable
fun HslPanel(config: ColorGradingConfig, update: (ColorGradingConfig.() -> ColorGradingConfig) -> Unit) {
    val ranges = config.normalizedHslRanges()
    var selectedIdx by remember { mutableIntStateOf(0) }
    val safeIdx = selectedIdx.coerceIn(0, ranges.lastIndex)
    val selectedRange = ranges[safeIdx]

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "8-Range HSL Selective Color",
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.primary
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ranges.indices.toList()) { idx ->
                val r = ranges[idx]
                val modified = !r.isDefault()
                FilterChip(
                    selected = idx == safeIdx,
                    onClick = { selectedIdx = idx },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("hsl_chip_${r.rangeName.lowercase()}"),
                    label = {
                        Text(
                            text = if (modified) "${r.rangeName} •" else r.rangeName,
                            fontSize = 12.sp
                        )
                    }
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${selectedRange.rangeName} Channel",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = {
                            val next = ranges.toMutableList()
                            next[safeIdx] = HslRangeAdjust(selectedRange.rangeName)
                            update { copy(hslRanges = next) }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Reset ${selectedRange.rangeName}", fontSize = 12.sp)
                    }
                }

                SliderRow("Hue Shift", selectedRange.hueShift, -180f, 180f, "%.0f°", defaultValue = 0f, testTag = "hsl_hue_slider") { v ->
                    val next = ranges.toMutableList()
                    next[safeIdx] = selectedRange.copy(hueShift = v)
                    update { copy(hslRanges = next) }
                }
                SliderRow("Saturation", selectedRange.saturation, -100f, 100f, "%.0f", defaultValue = 0f, testTag = "hsl_sat_slider") { v ->
                    val next = ranges.toMutableList()
                    next[safeIdx] = selectedRange.copy(saturation = v)
                    update { copy(hslRanges = next) }
                }
                SliderRow("Lightness", selectedRange.lightness, -100f, 100f, "%.0f", defaultValue = 0f, testTag = "hsl_light_slider") { v ->
                    val next = ranges.toMutableList()
                    next[safeIdx] = selectedRange.copy(lightness = v)
                    update { copy(hslRanges = next) }
                }
            }
        }
    }
}

@Composable
fun WheelsPanel(config: ColorGradingConfig, update: (ColorGradingConfig.() -> ColorGradingConfig) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ColorWheelSection(
            title = "Shadows Wheel",
            values = config.colorWheels.shadows,
            tagPrefix = "wheel_shadows",
            onChange = { next -> update { copy(colorWheels = colorWheels.copy(shadows = next)) } }
        )
        ColorWheelSection(
            title = "Midtones Wheel",
            values = config.colorWheels.midtones,
            tagPrefix = "wheel_midtones",
            onChange = { next -> update { copy(colorWheels = colorWheels.copy(midtones = next)) } }
        )
        ColorWheelSection(
            title = "Highlights Wheel",
            values = config.colorWheels.highlights,
            tagPrefix = "wheel_highlights",
            onChange = { next -> update { copy(colorWheels = colorWheels.copy(highlights = next)) } }
        )
    }
}

@Composable
private fun ColorWheelSection(
    title: String,
    values: ColorWheelValues,
    tagPrefix: String,
    onChange: (ColorWheelValues) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tagPrefix),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val previewColor = Color(
                        red = (0.5f + values.red / 200f).coerceIn(0f, 1f),
                        green = (0.5f + values.green / 200f).coerceIn(0f, 1f),
                        blue = (0.5f + values.blue / 200f).coerceIn(0f, 1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(previewColor)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )
                    Text(
                        title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                TextButton(
                    onClick = { onChange(ColorWheelValues()) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Reset", fontSize = 12.sp)
                }
            }

            SliderRow("Red", values.red, -100f, 100f, "%.0f", defaultValue = 0f, testTag = "${tagPrefix}_red") {
                onChange(values.copy(red = it))
            }
            SliderRow("Green", values.green, -100f, 100f, "%.0f", defaultValue = 0f, testTag = "${tagPrefix}_green") {
                onChange(values.copy(green = it))
            }
            SliderRow("Blue", values.blue, -100f, 100f, "%.0f", defaultValue = 0f, testTag = "${tagPrefix}_blue") {
                onChange(values.copy(blue = it))
            }
            SliderRow("Luminance", values.luminance, -100f, 100f, "%.0f", defaultValue = 0f, testTag = "${tagPrefix}_lum") {
                onChange(values.copy(luminance = it))
            }
        }
    }
}

@Composable
fun CurvesPanel(config: ColorGradingConfig, update: (ColorGradingConfig.() -> ColorGradingConfig) -> Unit) {
    var selectedChannel by remember { mutableIntStateOf(0) } // 0=Master, 1=R, 2=G, 3=B
    val channels = listOf("Master", "Red", "Green", "Blue")
    val curveColor = when (selectedChannel) {
        1 -> MaterialTheme.colorScheme.error
        2 -> Color(0xFF4ADE80)
        3 -> Color(0xFF60A5FA)
        else -> MaterialTheme.colorScheme.primary
    }
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val bgColor = MaterialTheme.colorScheme.surface

    val activePoints = when (selectedChannel) {
        1 -> config.curves.redPoints
        2 -> config.curves.greenPoints
        3 -> config.curves.bluePoints
        else -> config.curves.masterPoints
    }.ifEmpty { ColorCurveConfig.defaultIdentityPoints() }.sortedBy { it.x }

    fun savePoints(points: List<ColorPoint>) {
        val sorted = points.sortedBy { it.x }
        update {
            val nextCurves = when (selectedChannel) {
                1 -> curves.copy(redPoints = sorted)
                2 -> curves.copy(greenPoints = sorted)
                3 -> curves.copy(bluePoints = sorted)
                else -> curves.copy(masterPoints = sorted)
            }
            copy(curves = nextCurves)
        }
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            channels.forEachIndexed { idx, label ->
                FilterChip(
                    selected = selectedChannel == idx,
                    onClick = { selectedChannel = idx },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("curve_channel_${label.lowercase()}"),
                    label = { Text(label, fontSize = 12.sp) }
                )
            }
        }

        Text(
            text = "Tap graph to add point • Drag points to shape tone curve",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        var draggedIndex by remember(selectedChannel) { mutableStateOf<Int?>(null) }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(bgColor)
                .border(1.dp, gridColor, RoundedCornerShape(10.dp))
                .testTag("rgb_curves_canvas")
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(selectedChannel, activePoints) {
                        detectTapGestures { offset ->
                            val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val ny = (1f - offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val nearIdx = activePoints.indexOfFirst { p ->
                                hypot(p.x - nx, p.y - ny) < 0.08f
                            }
                            if (nearIdx >= 0 && activePoints.size > 2 && nearIdx != 0 && nearIdx != activePoints.lastIndex) {
                                // Remove interior point on tap
                                savePoints(activePoints.filterIndexed { i, _ -> i != nearIdx })
                            } else if (nearIdx < 0 && activePoints.size < 8) {
                                savePoints(activePoints + ColorPoint(nx, ny))
                            }
                        }
                    }
                    .pointerInput(selectedChannel, activePoints) {
                        detectDragGestures(
                            onDragStart = { start ->
                                val nx = (start.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val ny = (1f - start.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val nearest = activePoints.withIndex().minByOrNull { (_, p) ->
                                    hypot(p.x - nx, p.y - ny)
                                }
                                draggedIndex = if (nearest != null && hypot(nearest.value.x - nx, nearest.value.y - ny) < 0.14f) {
                                    nearest.index
                                } else {
                                    null
                                }
                            },
                            onDragEnd = { draggedIndex = null },
                            onDragCancel = { draggedIndex = null },
                            onDrag = { change, _ ->
                                val idx = draggedIndex ?: return@detectDragGestures
                                change.consume()
                                val nx = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val ny = (1f - change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val updated = activePoints.toMutableList()
                                if (idx in updated.indices) {
                                    val fixedX = when (idx) {
                                        0 -> 0f
                                        updated.lastIndex -> 1f
                                        else -> nx.coerceIn(
                                            (updated[idx - 1].x + 0.02f).coerceAtMost(0.98f),
                                            (updated[idx + 1].x - 0.02f).coerceAtLeast(0.02f)
                                        )
                                    }
                                    updated[idx] = ColorPoint(fixedX, ny)
                                    savePoints(updated)
                                }
                            }
                        )
                    }
            ) {
                val w = size.width
                val h = size.height
                // 4x4 grid lines
                for (g in 1..3) {
                    val x = w * g / 4f
                    val y = h * g / 4f
                    drawLine(gridColor.copy(alpha = 0.45f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                    drawLine(gridColor.copy(alpha = 0.45f), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                }
                // Diagonal identity guide
                drawLine(gridColor.copy(alpha = 0.7f), Offset(0f, h), Offset(w, 0f), strokeWidth = 1.5f)

                // Curve path
                val path = Path()
                activePoints.forEachIndexed { idx, p ->
                    val px = p.x * w
                    val py = (1f - p.y) * h
                    if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(path, color = curveColor, style = Stroke(width = 4f, cap = StrokeCap.Round))

                // Control point handles
                activePoints.forEach { p ->
                    val px = p.x * w
                    val py = (1f - p.y) * h
                    drawCircle(color = bgColor, radius = 10f, center = Offset(px, py))
                    drawCircle(color = curveColor, radius = 10f, center = Offset(px, py), style = Stroke(width = 3f))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { savePoints(ColorCurveConfig.defaultIdentityPoints()) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("reset_active_curve_btn")
            ) {
                Text("Reset ${channels[selectedChannel]}", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = { update { copy(curves = ColorCurveConfig()) } },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("reset_all_curves_btn")
            ) {
                Text("Reset All Curves", fontSize = 12.sp)
            }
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
        Text(
            "Professional Color Presets",
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(presets) { preset ->
                val isSelected = config.selectedPresetName == preset.name
                Surface(
                    modifier = Modifier
                        .width(116.dp)
                        .heightIn(min = 68.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(
                            if (isSelected) 2.dp else 1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable {
                            update {
                                copy(
                                    selectedPresetName = preset.name,
                                    exposure = preset.exposure,
                                    brightness = preset.brightness,
                                    contrast = preset.contrast,
                                    saturation = preset.saturation,
                                    vibrance = preset.vibrance,
                                    temperature = preset.temperature,
                                    tint = preset.tint,
                                    highlights = preset.highlights,
                                    shadows = preset.shadows,
                                    whites = preset.whites,
                                    blacks = preset.blacks,
                                    gamma = 1.0f,
                                    gain = 1.0f,
                                    lift = 0f,
                                    hue = 0f,
                                    vignette = preset.vignette,
                                    fade = preset.fade,
                                    sharpen = preset.sharpen,
                                    filmGrain = preset.filmGrain,
                                    curves = ColorCurveConfig(),
                                    colorWheels = com.example.engine.ColorWheelsConfig(),
                                    hslRanges = ColorGradingConfig.defaultHslRanges()
                                )
                            }
                        }
                        .testTag("preset_${preset.name.lowercase().replace(" ", "_").replace("&", "and")}"),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            preset.name,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            preset.category,
                            fontSize = 10.sp,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        SliderRow(
            label = "Preset Intensity",
            value = config.presetIntensity * 100f,
            min = 0f,
            max = 100f,
            format = "%.0f%%",
            defaultValue = 100f,
            testTag = "slider_preset_intensity"
        ) { pct ->
            update { copy(presetIntensity = (pct / 100f).coerceIn(0f, 1f)) }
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
    defaultValue: Float? = null,
    testTag: String? = null,
    onValueChange: (Float) -> Unit
) {
    val isModified = defaultValue != null && abs(value - defaultValue) > 0.005f
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (isModified) FontWeight.SemiBold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = String.format(Locale.US, format, value),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isModified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isModified && defaultValue != null) {
                    Text(
                        text = "Reset",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onValueChange(defaultValue) }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }
        }
        val sliderModifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
        Slider(
            value = value.coerceIn(min, max),
            onValueChange = onValueChange,
            valueRange = min..max,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = sliderModifier
        )
    }
}
