package com.example

import android.content.Context
import android.graphics.Bitmap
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
import com.example.domain.db.CricketExportRecordEntity
import com.example.domain.model.BroadcastCommentaryEntry
import com.example.domain.model.BroadcastGraphicItem
import com.example.domain.model.BroadcastProductionProject
import com.example.domain.model.BroadcastScoreboardModel
import com.example.domain.model.CricketMatchProject
import com.example.domain.model.FieldPositionItem
import com.example.domain.model.MatchEventEntry
import com.example.domain.model.MatchTacticalSession
import com.example.domain.model.PitchMapEntry
import com.example.domain.model.WagonWheelEntry
import com.example.domain.repository.CricketProRepository
import com.example.engine.CricketBroadcastExportState
import com.example.engine.CricketBroadcastExporter
import com.example.engine.CricketBroadcastOverlayOptions
import com.example.engine.TacticalReportExportResult
import com.example.ui.screens.BroadcastProductionStudioScreen
import com.example.ui.screens.CricketTacticalStudioScreen
import com.example.ui.theme.VisionCutTheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase E verification tests for broadcast overlay rendering, strict MP4 validation,
 * Media3 export error gating, Room v7 export history persistence, editable scoreboard UI,
 * and plain-text tactical summary export.
 *
 * NOTE: Runs in headless Robolectric (API 36). Hardware Media3 Transformer video encoding
 * is NOT claimed verified on a physical device here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class CricketPhaseEBroadcastAndExportTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun renderScoreboardOverlayBitmapProducesValidTransparentArgbBitmap() {
        val project = BroadcastProductionProject(
            matchId = "m_ov",
            projectTitle = "Final Broadcast",
            scoreboard = BroadcastScoreboardModel(
                teamHome = "Alpha XI",
                teamAway = "Beta XI",
                battingTeam = "Alpha XI",
                runs = 142,
                wickets = 3,
                overs = 15,
                ballsInCurrentOver = 4,
                targetScore = 180,
                batsman1 = "Opener One",
                batsman2 = "Opener Two",
                currentBowler = "Pacer One"
            ),
            graphicsLibrary = listOf(
                BroadcastGraphicItem(title = "Fifty Partnership", type = "Lower-Third", subtitle = "Alpha XI")
            ),
            commentaryLog = listOf(
                BroadcastCommentaryEntry(overNumber = "15.4", commentaryText = "Driven through extra cover for four", eventType = "BOUNDARY")
            )
        )

        val bmp = CricketBroadcastExporter.renderScoreboardOverlayBitmap(
            project = project,
            width = 1280,
            height = 720,
            options = CricketBroadcastOverlayOptions(
                includeScoreboard = true,
                includeLowerThirdGraphic = true,
                includeCommentaryTicker = true
            )
        )
        assertEquals(1280, bmp.width)
        assertEquals(720, bmp.height)
        assertEquals(Bitmap.Config.ARGB_8888, bmp.config)
        bmp.recycle()
    }

    @Test
    fun validateExportedFileRejectsMissingEmptyAndCorruptFilesAndCleansUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tmpDir = File(context.cacheDir, "phase_e_val_test").apply { mkdirs() }

        val missing = File(tmpDir, "does_not_exist.mp4")
        assertFalse(CricketBroadcastExporter.validateExportedFile(missing).isValid)

        val empty = File(tmpDir, "empty.mp4").apply { writeBytes(ByteArray(0)) }
        assertTrue(empty.exists())
        val emptyRes = CricketBroadcastExporter.validateExportedFile(empty, autoDeleteIfCorrupt = true)
        assertFalse(emptyRes.isValid)
        assertFalse("Zero-byte output must be deleted", empty.exists())

        val corrupt = File(tmpDir, "corrupt.mp4").apply { writeText("not a real mp4 container") }
        val corruptRes = CricketBroadcastExporter.validateExportedFile(corrupt, autoDeleteIfCorrupt = true)
        assertFalse(corruptRes.isValid)
        assertFalse("Corrupt output must be deleted", corrupt.exists())
    }

    @Test
    fun startBroadcastMp4ExportRefusesMissingSourceUriWithoutFakeSuccess() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val states = mutableListOf<CricketBroadcastExportState>()
        val handle = CricketBroadcastExporter.startBroadcastMp4Export(
            context = context,
            sourceUriString = "",
            project = BroadcastProductionProject(matchId = "m_fail")
        ) { state -> states.add(state) }

        assertEquals(null, handle)
        assertTrue(states.isNotEmpty())
        assertTrue(states.last() is CricketBroadcastExportState.Failed)
    }

    @Test
    fun exportTacticalTextReportWritesVerifiedNonEmptySummary() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val session = MatchTacticalSession(
            sessionId = "tac_e",
            matchId = "m_tac_e",
            fielders = listOf(FieldPositionItem(name = "Mid-Off", xNorm = 0.42f, yNorm = 0.65f)),
            wagonWheelEntries = listOf(
                WagonWheelEntry(batterName = "Batter A", angleDegrees = 45f, runs = 4, shotType = "Cover Drive", outcome = "Boundary")
            ),
            pitchMapEntries = listOf(
                PitchMapEntry(bowlerName = "Bowler B", pitchX = 0.5f, pitchY = 0.35f, lineCategory = "Off Stump", lengthCategory = "Good Length", outcome = "Dot")
            ),
            matchEvents = listOf(
                MatchEventEntry(overNumber = 4, eventDescription = "Cover drive boundary", eventType = "BOUNDARY")
            )
        )

        val result = CricketBroadcastExporter.exportTacticalTextReport(context, "m_tac_e", session)
        assertTrue(result is TacticalReportExportResult.Succeeded)
        val ok = result as TacticalReportExportResult.Succeeded
        assertTrue(ok.file.exists())
        assertTrue(ok.sizeBytes > 0L)
        val text = ok.file.readText(Charsets.UTF_8)
        assertTrue(text.contains("m_tac_e"))
        assertTrue(text.contains("Mid-Off"))
        assertTrue(text.contains("Cover Drive"))
        assertTrue(text.contains("Good Length"))
        assertTrue(text.contains("Cover drive boundary"))
        ok.file.delete()
    }

    @Test
    fun repositoryPersistsBroadcastMediaUriAndValidatedExportRecords() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        try {
            val repo = CricketProRepository(db.cricketDao(), context = context, ioDispatcher = Dispatchers.Unconfined)
            repo.saveMatch(
                CricketMatchProject(
                    matchId = "m_bc_e",
                    matchTitle = "Broadcast Match",
                    teamHome = "Home",
                    teamAway = "Away"
                )
            )
            val bc = BroadcastProductionProject(projectId = "bpp_e", matchId = "m_bc_e", projectTitle = "Broadcast E")
            repo.saveBroadcastProject(bc, mediaUri = "content://media/broadcast_src.mp4")
            assertEquals("content://media/broadcast_src.mp4", repo.getBroadcastMediaUri("m_bc_e"))

            val record = CricketExportRecordEntity(
                exportId = "exp_e1",
                broadcastId = bc.projectId,
                outputUri = "file:///exports/out.mp4",
                durationMs = 4500L,
                resolution = "1280x720",
                validated = true
            )
            repo.saveExportRecord(record)
            val loaded = repo.observeExportRecords().first()
            assertEquals(1, loaded.size)
            assertEquals("exp_e1", loaded.first().exportId)
            assertTrue(loaded.first().validated)
        } finally {
            db.close()
        }
    }

    @Test
    fun broadcastStudioScoreboardRollsOverOversAndDisablesExportWithoutSourceVideo() {
        composeRule.setContent {
            VisionCutTheme {
                BroadcastProductionStudioScreen(matchId = "m1", onNavigateBack = {})
            }
        }

        // Quick score updates including 6 legal balls rolling over to 1.0
        composeRule.onNodeWithTag("scoreboard_plus4_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("scoreboard_plus1_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("scoreboard_wicket_btn").performScrollTo().performClick()
        repeat(6) {
            composeRule.onNodeWithTag("scoreboard_add_ball_btn").performScrollTo().performClick()
        }
        composeRule.onNodeWithText("5 / 1", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Overs: 1.0", substring = true).assertIsDisplayed()

        // Switch to export tab and verify honest preview & disabled export without source video
        composeRule.onNodeWithTag("broadcast_tab_export").performScrollTo().performClick()
        composeRule.onNodeWithTag("broadcast_source_player_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("broadcast_preview_controls_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("broadcast_toggle_scoreboard").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("broadcast_toggle_graphic").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("broadcast_toggle_commentary").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("export_broadcast_mp4_btn").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun tacticalStudioReportsTabExportsVerifiedPlainTextReport() {
        composeRule.setContent {
            VisionCutTheme {
                CricketTacticalStudioScreen(matchId = "m_rep", onNavigateBack = {})
            }
        }
        composeRule.onNodeWithTag("tactical_tab_reports").performScrollTo().performClick()
        composeRule.onNodeWithTag("export_tactical_txt_report_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("tactical_report_status_text").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Saved verified report:", substring = true).assertIsDisplayed()
    }
}
