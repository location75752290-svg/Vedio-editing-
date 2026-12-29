package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.BattingAnalysisSession
import com.example.domain.model.BattingAnnotationItem
import com.example.domain.model.ShotClassificationType
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SubStage10_2BattingAnalysisTest {

    @Test
    fun testBattingSessionCreationAndShotClassification() {
        val session = BattingAnalysisSession(
            matchId = "m_100",
            playerId = "p_1",
            classification = ShotClassificationType.DRIVE
        )
        assertNotNull(session.sessionId)
        assertEquals("m_100", session.matchId)
        assertEquals(ShotClassificationType.DRIVE, session.classification)
        assertEquals("Balanced, head over front foot", session.technique.stanceNotes)
    }

    @Test
    fun testBattingAnnotationsAddition() {
        val annotation = BattingAnnotationItem(
            type = "Angle",
            label = "Bat-Pad Angle 45 deg",
            timestampMs = 1200L,
            notes = "Good alignment"
        )
        val session = BattingAnalysisSession(
            matchId = "m_101",
            playerId = "p_2",
            annotations = listOf(annotation)
        )
        assertEquals(1, session.annotations.size)
        assertEquals("Angle", session.annotations[0].type)
        assertEquals(1200L, session.annotations[0].timestampMs)
    }

    @Test
    fun testContextAvailability() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(context)
    }
}
