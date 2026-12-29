package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.BowlingAnalysisSession
import com.example.domain.model.BowlingAnnotationItem
import com.example.domain.model.BowlingActionType
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SubStage10_3BowlingAnalysisTest {

    @Test
    fun testBowlingSessionCreationAndActionType() {
        val session = BowlingAnalysisSession(
            matchId = "m_200",
            playerId = "p_bowl_1",
            actionType = BowlingActionType.FAST
        )
        assertNotNull(session.sessionId)
        assertEquals("m_200", session.matchId)
        assertEquals(BowlingActionType.FAST, session.actionType)
        assertEquals("Controlled approach, balanced momentum", session.technique.runUpNotes)
    }

    @Test
    fun testBowlingAnnotationsAddition() {
        val annotation = BowlingAnnotationItem(
            type = "Vector",
            label = "Release Vector 85 deg",
            timestampMs = 850L,
            notes = "Good upright seam position"
        )
        val session = BowlingAnalysisSession(
            matchId = "m_201",
            playerId = "p_bowl_2",
            annotations = listOf(annotation)
        )
        assertEquals(1, session.annotations.size)
        assertEquals("Vector", session.annotations[0].type)
        assertEquals(850L, session.annotations[0].timestampMs)
    }

    @Test
    fun testContextAvailability() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(context)
    }
}
