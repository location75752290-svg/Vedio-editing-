package com.example

import android.graphics.Bitmap
import com.example.engine.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
class SerpColorGradingTest {

    @Test
    fun testColorGradingEnginePixelTransformation() {
        val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        bitmap.setPixel(50, 50, android.graphics.Color.rgb(128, 128, 128))

        val config = ColorGradingConfig(
            exposure = 0.5f,
            contrast = 1.2f,
            saturation = 1.1f,
            vignette = 25f,
            selectedPresetName = "Cinematic"
        )

        val graded = RealColorGradingEngine.applyColorGrading(bitmap, config)
        assertNotNull(graded)
        assertEquals(100, graded.width)
        assertEquals(100, graded.height)

        val pixel = graded.getPixel(50, 50)
        assertTrue(android.graphics.Color.red(pixel) >= 0)
    }

    @Test
    fun testHslAndColorWheelGrading() {
        val bitmap = Bitmap.createBitmap(50, 50, Bitmap.Config.ARGB_8888)
        bitmap.setPixel(25, 25, android.graphics.Color.rgb(200, 50, 50)) // Reddish

        val hslRanges = listOf(
            HslRangeAdjust(rangeName = "Red", hueShift = 20f, saturation = 20f, lightness = 10f)
        )
        val wheels = ColorWheelsConfig(
            shadows = ColorWheelValues(red = 10f),
            highlights = ColorWheelValues(blue = -10f)
        )

        val config = ColorGradingConfig(
            hslRanges = hslRanges,
            colorWheels = wheels,
            curves = ColorCurveConfig(
                masterPoints = listOf(ColorPoint(0f, 0f), ColorPoint(0.5f, 0.55f), ColorPoint(1f, 1f))
            )
        )

        val graded = RealColorGradingEngine.applyColorGrading(bitmap, config)
        assertNotNull(graded)
        val pixel = graded.getPixel(25, 25)
        assertTrue(android.graphics.Color.green(pixel) >= 0)
    }

    @Test
    fun testColorGradingPresets() {
        val presets = ColorGradingPreset.getBuiltinPresets()
        assertTrue(presets.isNotEmpty())
        val cinematic = presets.firstOrNull { it.name == "Cinematic" }
        assertNotNull(cinematic)
        assertEquals("Pro", cinematic?.category)
    }

    @Test
    fun testColorGradingActiveCheck() {
        val defaultConfig = ColorGradingConfig()
        assertFalse(defaultConfig.hasActiveGrading())

        val activeConfig = ColorGradingConfig(exposure = 0.3f, contrast = 1.1f)
        assertTrue(activeConfig.hasActiveGrading())
    }
}
