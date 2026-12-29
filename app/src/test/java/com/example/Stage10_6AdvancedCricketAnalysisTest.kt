package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.AdvancedCricketAnalysisSession
import com.example.domain.model.AdvancedCricketAnnotation
import com.example.domain.model.CricketCalibrationConfig
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class Stage10_6AdvancedCricketAnalysisTest {

    @Test
    fun testCalibrationCalculations() {
        val config = CricketCalibrationConfig(
            referenceLengthMeters = 20.12f,
            referencePixels = 404.24f,
            isCalibrated = true
        )
        assertTrue(config.isCalibrated)
        assertEquals(20.12f, config.referenceLengthMeters, 0.01f)
        val meters = config.convertPixelsToMeters(202.12f)
        assertEquals(10.06f, meters, 0.1f)
    }

    @Test
    fun testAdvancedAnalysisSessionAndAnnotations() {
        val ann = AdvancedCricketAnnotation(
            type = "Angle",
            timestampMs = 1500L,
            label = "Elbow Angle 135 deg",
            notes = "Good leverage"
        )
        val session = AdvancedCricketAnalysisSession(
            matchId = "m_adv_1",
            playerId = "p_adv_1",
            sessionTitle = "Cover Drive Biomechanical Study",
            discipline = "Batting",
            annotations = listOf(ann),
            bookmarks = listOf(1500L, 3000L)
        )

        assertNotNull(session.sessionId)
        assertEquals("m_adv_1", session.matchId)
        assertEquals("Batting", session.discipline)
        assertEquals(1, session.annotations.size)
        assertEquals(2, session.bookmarks.size)
        assertEquals(1500L, session.annotations[0].timestampMs)
    }

    @Test
    fun testContextAvailability() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(context)
    }
}
