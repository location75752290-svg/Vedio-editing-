package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.MatchTacticalSession
import com.example.domain.model.WagonWheelEntry
import com.example.domain.model.PitchMapEntry
import com.example.domain.model.MatchEventEntry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SubStage10_4TacticalStudioTest {

    @Test
    fun testTacticalSessionDefaultFielders() {
        val session = MatchTacticalSession(matchId = "m_tactical_1")
        assertNotNull(session.sessionId)
        assertEquals("m_tactical_1", session.matchId)
        assertTrue(session.fielders.isNotEmpty())
        assertEquals(11, session.fielders.size)
    }

    @Test
    fun testWagonWheelAndPitchMapEntries() {
        val ww = WagonWheelEntry(batterName = "Virat Kohli", angleDegrees = 60f, runs = 4, shotType = "Drive", outcome = "Boundary")
        val pm = PitchMapEntry(bowlerName = "Anderson", pitchX = 0.5f, pitchY = 0.3f, lineCategory = "Off Stump", lengthCategory = "Good Length", outcome = "Dot")
        val ev = MatchEventEntry(overNumber = 10, eventDescription = "Boundary hit over extra cover", eventType = "BOUNDARY")

        val session = MatchTacticalSession(
            matchId = "m_tactical_2",
            wagonWheelEntries = listOf(ww),
            pitchMapEntries = listOf(pm),
            matchEvents = listOf(ev)
        )

        assertEquals(1, session.wagonWheelEntries.size)
        assertEquals(1, session.pitchMapEntries.size)
        assertEquals(1, session.matchEvents.size)
        assertEquals("Virat Kohli", session.wagonWheelEntries[0].batterName)
        assertEquals("Anderson", session.pitchMapEntries[0].bowlerName)
    }

    @Test
    fun testContextAvailability() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(context)
    }
}
