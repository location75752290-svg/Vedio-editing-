package com.example

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.domain.model.AdvancedCricketAnalysisSession
import com.example.domain.model.CricketMatchProject
import com.example.domain.model.SmartTrackingSession
import com.example.domain.repository.CricketMediaValidationState
import com.example.domain.repository.CricketProRepository
import com.example.engine.MediaUriStatus
import com.example.ui.components.CRICKET_FRAME_STEP_MS
import com.example.ui.components.CricketPlaybackControlsBar
import com.example.ui.components.CricketVideoPlayerPanel
import com.example.ui.components.clampCricketFrameStep
import com.example.ui.components.formatCricketTimestampMs
import com.example.ui.screens.AdvancedCricketAnalysisStudioScreen
import com.example.ui.screens.BattingAnalysisStudioScreen
import com.example.ui.screens.BowlingAnalysisStudioScreen
import com.example.ui.screens.SmartTrackingStudioScreen
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.VisionCutTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase D verification tests for Media3 1.5.1 playback component states, transport controls,
 * URI hydration helpers, and Cricket Pro video studio wiring.
 *
 * NOTE: Runs in headless Robolectric (API 36). Does NOT claim hardware codec decoding or
 * physical-device video playback verification.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class CricketPhaseDMedia3PlaybackTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun frameStepAndTimestampHelpersClampSafely() {
        assertEquals(0L, clampCricketFrameStep(0L, -CRICKET_FRAME_STEP_MS, 5000L))
        assertEquals(33L, clampCricketFrameStep(0L, CRICKET_FRAME_STEP_MS, 5000L))
        assertEquals(5000L, clampCricketFrameStep(4990L, CRICKET_FRAME_STEP_MS, 5000L))
        assertEquals(0L, clampCricketFrameStep(100L, -200L, 5000L))
        assertEquals(0L, clampCricketFrameStep(100L, 33L, 0L))

        assertEquals("00:00.0", formatCricketTimestampMs(0L))
        assertEquals("00:01.2", formatCricketTimestampMs(1250L))
        assertEquals("01:05.9", formatCricketTimestampMs(65_900L))
        assertEquals("00:00.0", formatCricketTimestampMs(-500L))
    }

    @Test
    fun playerPanelShowsHonestEmptyStateAndMissingUriState() {
        val missingUri = Uri.parse("content://com.example.missing/clip.mp4")
        var showMissing by mutableStateOf(false)

        composeRule.setContent {
            VisionCutTheme {
                CricketVideoPlayerPanel(
                    uri = if (showMissing) missingUri else null,
                    label = "Primary Clip",
                    accentColor = ElectricBlue,
                    isPlaying = false,
                    playbackSpeed = 1.0f,
                    validationState = if (showMissing) {
                        CricketMediaValidationState.MissingOrUnreadable(
                            uriString = missingUri.toString(),
                            status = MediaUriStatus.PERMISSION_REVOKED,
                            reason = "Read permission was revoked."
                        )
                    } else {
                        CricketMediaValidationState.Empty
                    },
                    onPickVideo = {},
                    testTagPrefix = "test_player"
                )
            }
        }

        composeRule.onNodeWithTag("test_player_empty_label").assertIsDisplayed()
        composeRule.onNodeWithTag("test_player_load_btn").assertIsDisplayed()

        composeRule.runOnIdle { showMissing = true }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("test_player_missing_reason").assertIsDisplayed()
        composeRule.onNodeWithText("Read permission was revoked.").assertIsDisplayed()
        composeRule.onNodeWithTag("test_player_relink_btn").assertIsDisplayed()
    }

    @Test
    fun playbackControlsDisableWithoutMediaAndStepAndSwitchSpeedWithMedia() {
        var hasMedia by mutableStateOf(false)
        var positionMs = 0L
        var selectedSpeed = 1.0f

        composeRule.setContent {
            VisionCutTheme {
                var pos by remember { mutableLongStateOf(0L) }
                var speed by remember { mutableFloatStateOf(1.0f) }
                var playing by remember { mutableStateOf(false) }

                CricketPlaybackControlsBar(
                    title = "TEST CONTROLS",
                    accentColor = ElectricBlue,
                    hasMedia = hasMedia,
                    isPlaying = playing,
                    currentPositionMs = pos,
                    durationMs = 100L,
                    playbackSpeed = speed,
                    onTogglePlayPause = { playing = !playing },
                    onSeekTo = { target ->
                        pos = target
                        positionMs = target
                    },
                    onStepFrame = { delta ->
                        val next = clampCricketFrameStep(pos, delta, 100L)
                        pos = next
                        positionMs = next
                    },
                    onSpeedSelected = { nextSpeed ->
                        speed = nextSpeed
                        selectedSpeed = nextSpeed
                    },
                    testTagPrefix = "ctrl"
                )
            }
        }

        composeRule.onNodeWithTag("ctrl_play_pause_btn").assertIsNotEnabled()
        composeRule.onNodeWithTag("ctrl_prev_frame_btn").assertIsNotEnabled()
        composeRule.onNodeWithTag("ctrl_next_frame_btn").assertIsNotEnabled()

        composeRule.runOnIdle { hasMedia = true }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ctrl_next_frame_btn").performClick()
        assertEquals(33L, positionMs)

        composeRule.onNodeWithTag("ctrl_next_frame_btn").performClick()
        composeRule.onNodeWithTag("ctrl_next_frame_btn").performClick()
        composeRule.onNodeWithTag("ctrl_next_frame_btn").performClick()
        assertEquals(100L, positionMs)

        composeRule.onNodeWithTag("ctrl_prev_frame_btn").performClick()
        assertEquals(67L, positionMs)

        composeRule.onNodeWithTag("ctrl_speed_0_25x").performClick()
        assertEquals(0.25f, selectedSpeed, 0.001f)

        composeRule.onNodeWithTag("ctrl_speed_0_5x").performClick()
        assertEquals(0.5f, selectedSpeed, 0.001f)

        composeRule.onNodeWithTag("ctrl_speed_1_0x").performClick()
        assertEquals(1.0f, selectedSpeed, 0.001f)
    }

    @Test
    fun repositoryHydratesPersistedTrackingAndAnalysisMediaUris() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        try {
            val repo = CricketProRepository(db.cricketDao(), context = context, ioDispatcher = Dispatchers.Unconfined)
            val match = CricketMatchProject(
                matchId = "m_phase_d",
                matchTitle = "Phase D Test Match",
                teamHome = "Home XI",
                teamAway = "Away XI"
            )
            repo.saveMatch(match)

            val tracking = SmartTrackingSession(sessionId = "trk_d", matchId = match.matchId)
            repo.saveTrackingSession(tracking, mediaUri = "content://media/tracking.mp4", trackingMode = "MANUAL")
            assertEquals("content://media/tracking.mp4", repo.getTrackingMediaUri(match.matchId))

            val adv = AdvancedCricketAnalysisSession(
                sessionId = "adv_d",
                matchId = match.matchId,
                playerId = "",
                sessionTitle = "Review"
            )
            repo.saveAdvancedSession(
                adv,
                primaryMediaUri = "content://media/review_a.mp4",
                comparisonMediaUri = "content://media/review_b.mp4"
            )
            assertEquals(
                "content://media/review_a.mp4" to "content://media/review_b.mp4",
                repo.getAnalysisMediaUris(adv.sessionId)
            )
        } finally {
            db.close()
        }
    }

    @Test
    fun battingBowlingTrackingAndAdvancedScreensRenderMedia3PanelsAndControls() {
        composeRule.setContent {
            VisionCutTheme {
                BattingAnalysisStudioScreen(matchId = "m1", onNavigateBack = {})
            }
        }
        composeRule.onNodeWithTag("batting_primary_player_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("batting_controls_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("batting_side_by_side_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("batting_comparison_player_panel").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("batting_sync_toggle_chip").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun bowlingStudioRendersComparisonPanelAndSyncToggle() {
        composeRule.setContent {
            VisionCutTheme {
                BowlingAnalysisStudioScreen(matchId = "m1", onNavigateBack = {})
            }
        }
        composeRule.onNodeWithTag("bowling_primary_player_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("bowling_controls_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bowling_side_by_side_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("bowling_comparison_player_panel").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bowling_sync_toggle_chip").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun smartTrackingAndAdvancedStudiosKeepHonestLabelsAndRenderPlayerPanels() {
        var mode by mutableStateOf("tracking")
        composeRule.setContent {
            VisionCutTheme {
                if (mode == "tracking") {
                    SmartTrackingStudioScreen(matchId = "m1", onNavigateBack = {})
                } else {
                    AdvancedCricketAnalysisStudioScreen(matchId = "m1", onNavigateBack = {})
                }
            }
        }
        composeRule.onNodeWithTag("tracking_player_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("tracking_controls_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tracking_tab_timeline").performScrollTo().performClick()
        composeRule.onNodeWithTag("tracking_sync_timeline_unavailable_btn").performScrollTo().assertIsNotEnabled()

        composeRule.runOnIdle { mode = "advanced" }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("advanced_primary_player_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("advanced_controls_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("advanced_side_by_side_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("advanced_comparison_player_panel").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("advanced_sync_toggle_chip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("advanced_bookmark_frame_btn").performScrollTo().assertIsDisplayed()
    }
}
