package com.example

import com.example.domain.model.BallTrackPoint
import com.example.domain.model.BroadcastScoreboardModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase I verification tests (D-A10):
 * - Manual BallTrackPoint defaults to 0f confidence (no fabricated confidence value).
 * - BroadcastScoreboardModel CRR returns 0f when no legal balls have been bowled.
 */
class CricketPhaseITest {

    @Test
    fun ballTrackPointDefaultsToZeroConfidence() {
        val point = BallTrackPoint(
            timestampMs = 500L,
            xNorm = 0.45f,
            yNorm = 0.60f
        )
        assertEquals(0f, point.confidence, 0.0001f)
    }

    @Test
    fun currentRunRateIsZeroWhenNoLegalBallsBowled() {
        val scoreboard = BroadcastScoreboardModel(
            runs = 12,
            wickets = 0,
            overs = 0,
            ballsInCurrentOver = 0
        )
        assertEquals(0f, scoreboard.currentRunRate, 0.0001f)
    }

    @Test
    fun currentRunRateComputesAccuratelyOnceLegalBallsBowled() {
        val scoreboard = BroadcastScoreboardModel(
            runs = 36,
            wickets = 1,
            overs = 4,
            ballsInCurrentOver = 0
        )
        assertEquals(9.0f, scoreboard.currentRunRate, 0.01f)
        assertTrue(scoreboard.currentRunRate > 0f)
    }
}
