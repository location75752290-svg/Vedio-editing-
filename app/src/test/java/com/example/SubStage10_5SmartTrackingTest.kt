package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.SmartTrackingSession
import com.example.domain.model.PlayerTrackPoint
import com.example.domain.model.BallTrackPoint
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SubStage10_5SmartTrackingTest {

    @Test
    fun testSmartTrackingSessionCreation() {
        val session = SmartTrackingSession(matchId = "m_track_1")
        assertNotNull(session.sessionId)
        assertEquals("m_track_1", session.matchId)
        assertTrue(session.playerTracks.isEmpty())
        assertTrue(session.ballTrajectory.isEmpty())
    }

    @Test
    fun testPlayerAndBallTrackingPointsAddition() {
        val pt = PlayerTrackPoint(
            timestampMs = 100L,
            playerId = "p_batter",
            playerName = "Batter",
            leftNorm = 0.4f,
            topNorm = 0.5f,
            rightNorm = 0.5f,
            bottomNorm = 0.8f
        )
        val bp = BallTrackPoint(
            timestampMs = 250L,
            xNorm = 0.5f,
            yNorm = 0.4f,
            isManualMarked = true
        )

        val session = SmartTrackingSession(
            matchId = "m_track_2",
            playerTracks = listOf(pt),
            ballTrajectory = listOf(bp)
        )

        assertEquals(1, session.playerTracks.size)
        assertEquals(1, session.ballTrajectory.size)
        assertEquals("p_batter", session.playerTracks[0].playerId)
        assertTrue(session.ballTrajectory[0].isManualMarked)
    }

    @Test
    fun testContextAvailability() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(context)
    }
}
