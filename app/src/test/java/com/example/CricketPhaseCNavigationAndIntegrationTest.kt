package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.domain.model.BallTrackPoint
import com.example.domain.model.BattingAnalysisSession
import com.example.domain.model.BowlingAnalysisSession
import com.example.domain.model.CricketMatchFormat
import com.example.domain.model.CricketMatchProject
import com.example.domain.model.CricketPlayerProfile
import com.example.domain.model.MatchEventEntry
import com.example.domain.model.MatchTacticalSession
import com.example.domain.model.PlayerRole
import com.example.domain.model.SmartTrackingSession
import com.example.domain.model.WagonWheelEntry
import com.example.domain.repository.CricketProRepository
import com.example.ui.navigation.AppNavigation
import com.example.ui.navigation.AppScreen
import com.example.ui.theme.VisionCutTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CricketPhaseCNavigationAndIntegrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createTestDb(context: Context): AppDatabase =
        Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()

    @Test
    fun homeEntryNavigatesToCricketWorkspaceAndBack() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = createTestDb(context)
        try {
            val cricketRepo = CricketProRepository(db.cricketDao(), context, Dispatchers.Unconfined)
            composeRule.setContent {
                VisionCutTheme {
                    AppNavigation(
                        initialScreen = AppScreen.MAIN,
                        cricketRepository = cricketRepo
                    )
                }
            }

            composeRule.onNodeWithTag("home_cricket_pro_btn")
                .performScrollTo()
                .assertIsDisplayed()
                .performClick()

            composeRule.onNodeWithTag("cricket_workspace_root").assertIsDisplayed()

            composeRule.onNodeWithTag("close_cricket_workspace").performClick()
            composeRule.onNodeWithTag("home_cricket_pro_btn").assertIsDisplayed()
        } finally {
            db.close()
        }
    }

    @Test
    fun workspaceCreatesMatchAndLaunchesAllSixCricketStudios() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = createTestDb(context)
        try {
            val cricketRepo = CricketProRepository(db.cricketDao(), context, Dispatchers.Unconfined)
            composeRule.setContent {
                VisionCutTheme {
                    AppNavigation(
                        initialScreen = AppScreen.CRICKET_WORKSPACE,
                        cricketRepository = cricketRepo
                    )
                }
            }

            // Create match via real UI dialog (persisted to Room v7)
            composeRule.onNodeWithTag("card_new_match").performClick()
            composeRule.onNodeWithTag("input_match_title").performTextInput("District Cup Final")
            composeRule.onNodeWithTag("input_home_team").performTextInput("Falcons")
            composeRule.onNodeWithTag("input_away_team").performTextInput("Strikers")
            composeRule.onNodeWithTag("confirm_create_match_btn").performClick()
            composeRule.waitForIdle()

            val persistedMatches = runBlocking { cricketRepo.observeAllMatches().first() }
            assertEquals(1, persistedMatches.size)
            assertEquals("District Cup Final", persistedMatches[0].matchTitle)

            // Verify every single child studio is reachable and returns cleanly to Workspace
            val studioPairs = listOf(
                "open_cricket_batting_btn" to ("batting_analysis_studio_root" to "close_batting_studio"),
                "open_cricket_bowling_btn" to ("bowling_analysis_studio_root" to "close_bowling_studio"),
                "open_cricket_tactical_btn" to ("tactical_studio_root" to "close_tactical_studio"),
                "open_cricket_tracking_btn" to ("smart_tracking_studio_root" to "close_smart_tracking"),
                "open_cricket_advanced_btn" to ("advanced_cricket_studio_root" to "close_advanced_cricket_studio"),
                "open_cricket_broadcast_btn" to ("broadcast_production_studio_root" to "close_broadcast_studio")
            )

            studioPairs.forEach { (launchTag, rootAndClose) ->
                val (rootTag, closeTag) = rootAndClose
                composeRule.onNodeWithTag(launchTag).performScrollTo().performClick()
                composeRule.waitForIdle()
                composeRule.onNodeWithTag(rootTag).assertIsDisplayed()
                composeRule.onNodeWithTag(closeTag).performClick()
                composeRule.waitForIdle()
                composeRule.onNodeWithTag("cricket_workspace_root").assertIsDisplayed()
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun crossModuleRoomDataFlowsFromMatchAndStudiosIntoAdvancedAndBroadcast() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = createTestDb(context)
        try {
            val cricketRepo = CricketProRepository(db.cricketDao(), context, Dispatchers.Unconfined)
            runBlocking {
                val match = CricketMatchProject(
                    matchId = "m_integ",
                    matchTitle = "Regional Final",
                    teamHome = "North XI",
                    teamAway = "South XI",
                    format = CricketMatchFormat.ODI
                )
                cricketRepo.saveMatch(match)
                cricketRepo.savePlayer(CricketPlayerProfile(playerId = "p1", playerName = "Opener One", role = PlayerRole.BATSMAN), "m_integ")
                cricketRepo.savePlayer(CricketPlayerProfile(playerId = "p2", playerName = "Opener Two", role = PlayerRole.ALL_ROUNDER), "m_integ")
                cricketRepo.saveBattingSession(BattingAnalysisSession(sessionId = "bs1", matchId = "m_integ", playerId = "p1"))
                cricketRepo.saveBowlingSession(BowlingAnalysisSession(sessionId = "bw1", matchId = "m_integ", playerId = "p2"))
                cricketRepo.saveTacticalSession(
                    MatchTacticalSession(
                        sessionId = "ts1",
                        matchId = "m_integ",
                        wagonWheelEntries = listOf(WagonWheelEntry(id = "ww1", batterName = "Opener One", angleDegrees = 120f, runs = 4, shotType = "Drive", outcome = "Boundary")),
                        matchEvents = listOf(MatchEventEntry(id = "ev1", overNumber = 3, eventDescription = "Opening boundary through cover", eventType = "BOUNDARY"))
                    )
                )
                cricketRepo.saveTrackingSession(
                    SmartTrackingSession(
                        sessionId = "tr1",
                        matchId = "m_integ",
                        ballTrajectory = listOf(BallTrackPoint(frameId = "bf1", timestampMs = 400L, xNorm = 0.4f, yNorm = 0.5f, isManualMarked = true)),
                        isAutoDetectionEnabled = false
                    )
                )
            }

            composeRule.setContent {
                VisionCutTheme {
                    AppNavigation(
                        initialScreen = AppScreen.CRICKET_WORKSPACE,
                        cricketRepository = cricketRepo
                    )
                }
            }
            composeRule.waitForIdle()

            // Verify Tracking -> Advanced direct handoff with live Room v7 counts
            composeRule.onNodeWithTag("open_cricket_tracking_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("tracking_tab_session").performScrollTo().performClick()
            composeRule.onNodeWithTag("send_tracking_to_advanced_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("advanced_cricket_studio_root").assertIsDisplayed()
            composeRule.onNodeWithTag("advanced_linked_data_card").assertIsDisplayed()
            composeRule.onNodeWithText("Bat: 1").assertIsDisplayed()
            composeRule.onNodeWithText("Bowl: 1").assertIsDisplayed()
            composeRule.onNodeWithText("Ball Pts: 1").assertIsDisplayed()
            composeRule.onNodeWithText("Shots: 1").assertIsDisplayed()

            // Return to Workspace and open Broadcast Studio -> Sync from Match & Tactical Studio
            composeRule.onNodeWithTag("close_advanced_cricket_studio").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("open_cricket_broadcast_btn").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("sync_broadcast_from_match_btn").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithText("North XI (One Day International)").assertIsDisplayed()
            assertTrue(composeRule.onAllNodesWithText("Opener One", substring = true).fetchSemanticsNodes().isNotEmpty())
            assertTrue(composeRule.onAllNodesWithText("Opener Two", substring = true).fetchSemanticsNodes().isNotEmpty())

            val persistedBroadcast = runBlocking { cricketRepo.observeBroadcastProject("m_integ").first() }
            assertEquals("North XI", persistedBroadcast?.scoreboard?.teamHome)
            assertEquals("South XI", persistedBroadcast?.scoreboard?.teamAway)
            assertTrue(persistedBroadcast?.commentaryLog?.any { it.commentaryText.contains("Opening boundary through cover") } == true)
        } finally {
            db.close()
        }
    }
}
