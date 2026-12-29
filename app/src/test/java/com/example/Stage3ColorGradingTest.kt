package com.example

import android.graphics.Bitmap
import android.graphics.Color
import androidx.annotation.OptIn
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.domain.model.ProjectCutItem
import com.example.domain.model.VisionCutProjectData
import com.example.engine.ColorCurveConfig
import com.example.engine.ColorGradingConfig
import com.example.engine.ColorGradingPreset
import com.example.engine.ColorGradingShaderParams
import com.example.engine.ColorGradingSidecarStore
import com.example.engine.ColorPoint
import com.example.engine.ColorWheelValues
import com.example.engine.ColorWheelsConfig
import com.example.engine.HslRangeAdjust
import com.example.engine.Media3ExportEffectBuilder
import com.example.engine.Media3VideoExportSpec
import com.example.engine.RealColorGradingEngine
import com.example.engine.SerpColorGradingGlEffect
import com.example.engine.SerpProGradeConfig
import com.example.ui.components.SerpColorGradingStudio
import com.example.ui.theme.VisionCutTheme
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33], qualifiers = "w360dp-h640dp-xhdpi")
class Stage3ColorGradingTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun testHasActiveGradingDetectsCurvesWheelsLuminanceAndHsl() {
        assertFalse(ColorGradingConfig().hasActiveGrading())
        assertFalse(ColorGradingConfig(selectedPresetName = "Natural").hasActiveGrading())

        assertTrue(
            ColorGradingConfig(
                curves = ColorCurveConfig(
                    masterPoints = listOf(ColorPoint(0f, 0f), ColorPoint(0.5f, 0.7f), ColorPoint(1f, 1f))
                )
            ).hasActiveGrading()
        )
        assertTrue(
            ColorGradingConfig(
                colorWheels = ColorWheelsConfig(midtones = ColorWheelValues(red = 15f))
            ).hasActiveGrading()
        )
        assertTrue(
            ColorGradingConfig(
                colorWheels = ColorWheelsConfig(shadows = ColorWheelValues(luminance = -20f))
            ).hasActiveGrading()
        )
        assertTrue(
            ColorGradingConfig(
                hslRanges = ColorGradingConfig.defaultHslRanges().map {
                    if (it.rangeName == "Cyan") it.copy(saturation = 30f) else it
                }
            ).hasActiveGrading()
        )
    }

    @Test
    fun testResolveEffectiveConfigBlendsPresetIntensity() {
        val config = ColorGradingConfig(
            selectedPresetName = "Cinematic",
            presetIntensity = 0.5f,
            exposure = 1.0f,
            contrast = 1.4f,
            saturation = 0.6f,
            vignette = 40f,
            colorWheels = ColorWheelsConfig(midtones = ColorWheelValues(blue = 20f, luminance = 10f))
        )
        val half = config.resolveEffectiveConfig()
        assertEquals(0.5f, half.exposure, 0.001f)
        assertEquals(1.2f, half.contrast, 0.001f)
        assertEquals(0.8f, half.saturation, 0.001f)
        assertEquals(20f, half.vignette, 0.001f)
        assertEquals(10f, half.colorWheels.midtones.blue, 0.001f)
        assertEquals(5f, half.colorWheels.midtones.luminance, 0.001f)

        val zero = config.copy(presetIntensity = 0f).resolveEffectiveConfig()
        assertEquals(0f, zero.exposure, 0.001f)
        assertEquals(1.0f, zero.contrast, 0.001f)
        assertEquals(1.0f, zero.saturation, 0.001f)
    }

    @Test
    fun testWhitesBlacksAndVibranceModifyExpectedPixels() {
        val src = Bitmap.createBitmap(4, 1, Bitmap.Config.ARGB_8888)
        src.setPixel(0, 0, Color.rgb(20, 20, 20))     // dark shadow
        src.setPixel(1, 0, Color.rgb(215, 215, 215))  // bright highlight
        src.setPixel(2, 0, Color.rgb(120, 100, 100))  // low-sat reddish
        src.setPixel(3, 0, Color.rgb(240, 20, 20))    // high-sat red

        val whiteBoosted = RealColorGradingEngine.applyColorGrading(src, ColorGradingConfig(whites = 80f))
        assertTrue(
            "Expected whites to lift highlight pixel",
            Color.red(whiteBoosted.getPixel(1, 0)) > Color.red(src.getPixel(1, 0)) + 15
        )
        assertEquals(
            "Expected whites not to shift deep black pixel",
            Color.red(src.getPixel(0, 0)),
            Color.red(whiteBoosted.getPixel(0, 0))
        )

        val blackCrushed = RealColorGradingEngine.applyColorGrading(src, ColorGradingConfig(blacks = -80f))
        assertTrue(
            "Expected negative blacks to darken shadow pixel",
            Color.red(blackCrushed.getPixel(0, 0)) < Color.red(src.getPixel(0, 0)) - 10
        )

        val vibranced = RealColorGradingEngine.applyColorGrading(src, ColorGradingConfig(vibrance = 100f))
        val origSpreadLow = Color.red(src.getPixel(2, 0)) - Color.green(src.getPixel(2, 0))
        val newSpreadLow = Color.red(vibranced.getPixel(2, 0)) - Color.green(vibranced.getPixel(2, 0))
        assertTrue("Expected vibrance to boost low-sat pixel chroma", newSpreadLow > origSpreadLow)
    }

    @Test
    fun testVignetteDoubleDivisionBugFixed() {
        val src = Bitmap.createBitmap(101, 101, Bitmap.Config.ARGB_8888)
        for (y in 0 until 101) {
            for (x in 0 until 101) {
                src.setPixel(x, y, Color.rgb(200, 200, 200))
            }
        }
        val graded = RealColorGradingEngine.applyColorGrading(src, ColorGradingConfig(vignette = 100f))
        val center = Color.red(graded.getPixel(50, 50))
        val corner = Color.red(graded.getPixel(0, 0))
        assertTrue("Center should remain bright ($center)", center >= 190)
        assertTrue("Corner should be markedly darkened ($corner vs $center)", corner < 80)
    }

    @Test
    fun testNegativeLiftAndGammaAreNanSafe() {
        val src = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        src.setPixel(0, 0, Color.rgb(10, 10, 10))
        src.setPixel(1, 1, Color.rgb(200, 150, 100))

        val graded = RealColorGradingEngine.applyColorGrading(
            src,
            ColorGradingConfig(lift = -0.8f, gamma = 0.5f, gain = 1.0f)
        )
        assertEquals(0, Color.red(graded.getPixel(0, 0)))
        assertTrue(Color.red(graded.getPixel(1, 1)) in 0..255)
    }

    @Test
    fun testSharpenWheelMidtonesLuminanceHueAndDeterministicGrain() {
        // 5x5 vertical edge for sharpen test
        val edge = Bitmap.createBitmap(5, 5, Bitmap.Config.ARGB_8888)
        for (y in 0 until 5) {
            for (x in 0 until 5) {
                val v = if (x < 2) 80 else 180
                edge.setPixel(x, y, Color.rgb(v, v, v))
            }
        }
        val sharpened = RealColorGradingEngine.applyColorGrading(edge, ColorGradingConfig(sharpen = 100f))
        assertTrue("Left side of edge should drop darker", Color.red(sharpened.getPixel(1, 2)) < 80)
        assertTrue("Right side of edge should boost brighter", Color.red(sharpened.getPixel(2, 2)) > 180)

        // Midtones wheel + luminance
        val mid = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        mid.setPixel(0, 0, Color.rgb(128, 128, 128))
        val wheeled = RealColorGradingEngine.applyColorGrading(
            mid,
            ColorGradingConfig(
                colorWheels = ColorWheelsConfig(midtones = ColorWheelValues(red = 60f, luminance = 40f))
            )
        )
        assertTrue(Color.red(wheeled.getPixel(0, 0)) > Color.blue(wheeled.getPixel(0, 0)) + 10)
        assertTrue(Color.green(wheeled.getPixel(0, 0)) > 128)

        // Global hue shifts pure red away from red
        val redBmp = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        redBmp.setPixel(0, 0, Color.rgb(220, 40, 40))
        val hueShifted = RealColorGradingEngine.applyColorGrading(redBmp, ColorGradingConfig(hue = 120f))
        assertTrue(Color.green(hueShifted.getPixel(0, 0)) > Color.red(hueShifted.getPixel(0, 0)))

        // Deterministic film grain matches across calls
        val g1 = RealColorGradingEngine.applyColorGrading(mid, ColorGradingConfig(filmGrain = 60f))
        val g2 = RealColorGradingEngine.applyColorGrading(mid, ColorGradingConfig(filmGrain = 60f))
        assertEquals(g1.getPixel(0, 0), g2.getPixel(0, 0))
    }

    @Test
    @OptIn(UnstableApi::class)
    fun testShaderParamsParityAndCurveLut256() {
        val curves = ColorCurveConfig(
            masterPoints = listOf(ColorPoint(0f, 0.1f), ColorPoint(0.5f, 0.7f), ColorPoint(1f, 0.95f))
        )
        val cfg = ColorGradingConfig(
            exposure = 1.0f,
            vignette = 50f,
            sharpen = 100f,
            gamma = 2.0f,
            curves = curves
        )
        val params = ColorGradingShaderParams.fromConfig(cfg)
        assertEquals(2.0f, params.exposureMultiplier, 0.001f)
        assertEquals(0.5f, params.vignette, 0.001f)
        assertEquals(0.65f, params.sharpenAmount, 0.001f)
        assertEquals(0.5f, params.invGamma, 0.001f)
        assertTrue(params.hasCustomCurves)
        assertEquals(256 * 4, params.curveLutRgba256.size)

        val midLutR = (params.curveLutRgba256[128 * 4].toInt() and 0xFF) / 255.0
        val expected = RealColorGradingEngine.evaluateCurve(curves.masterPoints, 128.0 / 255.0)
        assertEquals(expected, midLutR, 0.02)

        assertTrue(SerpColorGradingGlEffect(ColorGradingConfig()).isNoOp(1080, 1920))
        assertFalse(SerpColorGradingGlEffect(cfg).isNoOp(1080, 1920))
    }

    @Test
    @OptIn(UnstableApi::class)
    fun testMedia3ExportEffectBuilderOrderingAndNoDuplicateVignetteOrSharpen() {
        val proGrade = ColorGradingConfig(
            exposure = 0.4f,
            vignette = 40f,
            sharpen = 50f
        )
        val effects = Media3ExportEffectBuilder.buildCoreVideoEffects(
            spec = Media3VideoExportSpec(
                rotationDegrees = 90f,
                grade = SerpProGradeConfig(vignette = 60f, sharpen = 60f),
                proColorGrading = proGrade
            )
        )
        val rotIdx = effects.indexOfFirst { it is ScaleAndRotateTransformation }
        val proIdx = effects.indexOfFirst { it is SerpColorGradingGlEffect }
        assertTrue("Transform must precede pro color grading", rotIdx in 0 until proIdx)
        assertTrue("No duplicate OverlayEffect vignette when pro shader handles vignette", effects.none { it is OverlayEffect })
        assertTrue("No duplicate Contrast sharpen when pro shader handles sharpen", effects.none { it is Contrast })

        // Legacy path preserved when proColorGrading is null
        val legacyEffects = Media3ExportEffectBuilder.buildCoreVideoEffects(
            spec = Media3VideoExportSpec(
                grade = SerpProGradeConfig(vignette = 60f, sharpen = 60f),
                proColorGrading = null
            )
        )
        assertTrue(legacyEffects.none { it is SerpColorGradingGlEffect })
        assertTrue(legacyEffects.any { it is OverlayEffect })
        assertTrue(legacyEffects.any { it is Contrast })
    }

    @Test
    fun testPerClipVcpSerializationSidecarAndBackwardCompatibility() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val clip1Grade = ColorGradingConfig(
            exposure = 0.6f,
            selectedPresetName = "Teal & Orange",
            colorWheels = ColorWheelsConfig(midtones = ColorWheelValues(red = 25f, luminance = 10f))
        )
        val clip2Grade = ColorGradingConfig(saturation = 0f, contrast = 1.4f, selectedPresetName = "Black & White")

        val sidecarName = ColorGradingSidecarStore.buildFileName("proj_test", "clip_1")
        val saveRes = ColorGradingSidecarStore.saveConfig(context, sidecarName, clip1Grade)
        assertTrue(saveRes.isSuccess)
        val loaded = ColorGradingSidecarStore.loadConfig(context, sidecarName)
        assertNotNull(loaded)
        assertEquals(0.6f, loaded!!.exposure, 0.001f)
        assertEquals(25f, loaded.colorWheels.midtones.red, 0.001f)

        val project = VisionCutProjectData(
            id = "proj_test",
            name = "Grade Test",
            createdTimeMs = 1L,
            lastModifiedMs = 2L,
            videoUri = "content://video/1",
            videoDurationMs = 10_000L,
            cuts = listOf(
                ProjectCutItem(id = "c1", startMs = 0L, endMs = 5_000L, colorGrading = clip1Grade),
                ProjectCutItem(id = "c2", startMs = 5_000L, endMs = 10_000L, colorGrading = clip2Grade)
            )
        )
        val gson = Gson()
        val json = gson.toJson(project)
        val restored = gson.fromJson(json, VisionCutProjectData::class.java)
        assertEquals("Teal & Orange", restored.cuts[0].colorGrading?.selectedPresetName)
        assertEquals("Black & White", restored.cuts[1].colorGrading?.selectedPresetName)

        // Backward compatibility: JSON without colorGrading field deserializes safely to null
        val legacyCut = gson.fromJson("""{"id":"old","startMs":0,"endMs":1000}""", ProjectCutItem::class.java)
        assertEquals(null, legacyCut.colorGrading)
    }

    @Test
    fun testSerpColorGradingStudioTabsControlsResetCancelApply() {
        var latestConfig = ColorGradingConfig(exposure = 0.5f)
        var applied = false
        var cancelled = false

        composeRule.setContent {
            VisionCutTheme {
                SerpColorGradingStudio(
                    config = latestConfig,
                    maxPanelHeight = 380.dp,
                    onConfigChanged = { latestConfig = it },
                    onApply = { applied = true },
                    onCancel = { cancelled = true }
                )
            }
        }

        composeRule.onNodeWithTag("color_grading_studio_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("compare_original_btn").assertIsDisplayed()

        // Navigate to Wheels tab and verify Midtones wheel exists (scroll inside compact panel)
        composeRule.onNodeWithTag("grading_tab_wheels").performScrollTo().performClick()
        composeRule.onNodeWithText("Midtones Wheel").performScrollTo().assertIsDisplayed()

        // Navigate to Curves tab and verify interactive curve canvas exists
        composeRule.onNodeWithTag("grading_tab_curves").performScrollTo().performClick()
        composeRule.onNodeWithTag("rgb_curves_canvas").performScrollTo().assertIsDisplayed()

        // Reset All resets exposure to 0f
        composeRule.onNodeWithTag("reset_grading_btn").performClick()
        assertEquals(0f, latestConfig.exposure, 0.001f)

        composeRule.onNodeWithTag("color_grading_apply_btn").performClick()
        assertTrue(applied)

        composeRule.onNodeWithTag("color_grading_cancel_btn").performClick()
        assertTrue(cancelled)
    }

    @Test
    fun testBuiltinPresetsCountAndVibranceField() {
        val landscape = ColorGradingPreset.getBuiltinPresets().firstOrNull { it.name == "Landscape" }
        assertNotNull(landscape)
        assertEquals(15f, landscape!!.vibrance, 0.001f)
    }
}
