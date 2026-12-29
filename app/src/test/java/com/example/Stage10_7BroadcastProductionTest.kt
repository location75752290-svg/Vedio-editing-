package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.BroadcastScoreboardModel
import com.example.domain.model.BroadcastGraphicItem
import com.example.domain.model.BroadcastCommentaryEntry
import com.example.domain.model.BroadcastProductionProject
import com.example.domain.model.MatchFormatType
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class Stage10_7BroadcastProductionTest {

    @Test
    fun testScoreboardCalculationsAndRunRate() {
        val scoreboard = BroadcastScoreboardModel(
            runs = 120,
            wickets = 2,
            overs = 10,
            ballsInCurrentOver = 3,
            targetScore = 180,
            format = MatchFormatType.T20
        )
        assertEquals("10.3", scoreboard.formattedOvers)
        assertEquals(63, scoreboard.totalLegalBalls)
        assertNotNull(scoreboard.currentRunRate)
        assertNotNull(scoreboard.requiredRunRate)
        assertTrue(scoreboard.currentRunRate > 0f)
    }

    @Test
    fun testBroadcastProductionProjectAndGraphics() {
        val graphic = BroadcastGraphicItem(title = "Custom Milestone", type = "Lower-Third")
        val comm = BroadcastCommentaryEntry(commentaryText = "Brilliant six over long-off!")
        val project = BroadcastProductionProject(
            matchId = "m_broadcast_1",
            projectTitle = "Grand Final Live",
            graphicsLibrary = listOf(graphic),
            commentaryLog = listOf(comm)
        )

        assertNotNull(project.projectId)
        assertEquals("m_broadcast_1", project.matchId)
        assertEquals(1, project.graphicsLibrary.size)
        assertEquals(1, project.commentaryLog.size)
        assertEquals("Custom Milestone", project.graphicsLibrary[0].title)
    }

    @Test
    fun testContextAvailability() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(context)
    }
}
