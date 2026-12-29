package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.CricketMatchFormat
import com.example.domain.model.CricketMatchProject
import com.example.domain.model.CricketPlayerProfile
import com.example.domain.model.PlayerRole
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SubStage10_1CricketWorkspaceTest {

    @Test
    fun testCricketMatchProjectCreation() {
        val match = CricketMatchProject(
            matchTitle = "Test Match Final",
            teamHome = "Australia",
            teamAway = "England",
            format = CricketMatchFormat.TEST,
            venue = "Melbourne Cricket Ground"
        )
        assertNotNull(match.matchId)
        assertEquals("Test Match Final", match.matchTitle)
        assertEquals("Australia", match.teamHome)
        assertEquals("England", match.teamAway)
        assertEquals(CricketMatchFormat.TEST, match.format)
        assertEquals("Melbourne Cricket Ground", match.venue)
    }

    @Test
    fun testCricketPlayerProfileCreation() {
        val player = CricketPlayerProfile(
            playerName = "Virat Kohli",
            role = PlayerRole.BATSMAN,
            battingStyle = "Right-hand Bat"
        )
        assertNotNull(player.playerId)
        assertEquals("Virat Kohli", player.playerName)
        assertEquals(PlayerRole.BATSMAN, player.role)
        assertEquals("Right-hand Bat", player.battingStyle)
    }

    @Test
    fun testContextAndApplicationState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(context)
    }
}
