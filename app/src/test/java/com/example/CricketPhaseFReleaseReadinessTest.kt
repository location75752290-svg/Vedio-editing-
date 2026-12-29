package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.domain.db.CricketExportRecordEntity
import com.example.domain.model.AdvancedCricketAnalysisSession
import com.example.domain.model.BallTrackPoint
import com.example.domain.model.BattingAnalysisSession
import com.example.domain.model.BowlingAnalysisSession
import com.example.domain.model.BroadcastProductionProject
import com.example.domain.model.BroadcastScoreboardModel
import com.example.domain.model.CricketCalibrationConfig
import com.example.domain.model.CricketMatchProject
import com.example.domain.model.CricketPlayerProfile
import com.example.domain.model.MatchEventEntry
import com.example.domain.model.MatchFormatType
import com.example.domain.model.MatchTacticalSession
import com.example.domain.model.PlayerRole
import com.example.domain.model.PlayerTrackPoint
import com.example.domain.model.SmartTrackingSession
import com.example.domain.model.WagonWheelEntry
import com.example.domain.repository.CricketMediaValidationState
import com.example.domain.repository.CricketProRepository
import com.example.engine.CricketBroadcastExporter
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase F release-readiness verification suite covering:
 * - Calibration math & zero/negative guards
 * - Scoreboard run-rate edge cases across T20 / ODI / Test
 * - Export output path traversal sanitization
 * - URI validation safety for empty / malformed / missing URIs
 * - Full 7-stage Cricket Pro Room v7 round-trip + cascade delete integrity
 * - Zero-fabricated-defaults invariant checks
 *
 * NOTE: Runs in headless Robolectric (API 36). Does NOT replace physical-device QA.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class CricketPhaseFReleaseReadinessTest {

    @Test
    fun calibrationConfigComputesPixelsPerMeterAndGuardsZeroValues() {
        val standard = CricketCalibrationConfig(referenceLengthMeters = 20.12f, referencePixels = 402.4f, isCalibrated = true)
        assertEquals(20.0f, standard.pixelsPerMeter, 0.01f)
        assertEquals(5.0f, standard.convertPixelsToMeters(100.0f), 0.01f)

        val zeroPixels = CricketCalibrationConfig(referenceLengthMeters = 20.12f, referencePixels = 0f)
        assertEquals(1.0f, zeroPixels.pixelsPerMeter, 0.001f)
        assertTrue(zeroPixels.convertPixelsToMeters(50f).isFinite())

        val zeroLength = CricketCalibrationConfig(referenceLengthMeters = 0f, referencePixels = 200f)
        assertTrue(zeroLength.pixelsPerMeter.isFinite())
        assertTrue(zeroLength.pixelsPerMeter > 0f)
    }

    @Test
    fun scoreboardRunRateMathHandlesZeroOversAndExceededTargetWithoutNaN() {
        val start = BroadcastScoreboardModel(runs = 0, overs = 0, ballsInCurrentOver = 0, targetScore = 0, format = MatchFormatType.T20)
        assertEquals(0f, start.currentRunRate, 0.001f)
        assertEquals(0f, start.requiredRunRate, 0.001f)
        assertTrue(start.currentRunRate.isFinite())
        assertTrue(start.requiredRunRate.isFinite())

        val chased = BroadcastScoreboardModel(runs = 155, overs = 18, ballsInCurrentOver = 2, targetScore = 150, format = MatchFormatType.T20)
        assertEquals(0f, chased.requiredRunRate, 0.001f)
        assertEquals("18.2", chased.formattedOvers)

        val odi = BroadcastScoreboardModel(runs = 100, overs = 20, ballsInCurrentOver = 0, targetScore = 250, format = MatchFormatType.ODI)
        assertEquals(5.0f, odi.currentRunRate, 0.01f)
        assertEquals(5.0f, odi.requiredRunRate, 0.01f)

        val test = BroadcastScoreboardModel(runs = 180, overs = 60, ballsInCurrentOver = 0, targetScore = 270, format = MatchFormatType.TEST)
        assertEquals(3.0f, test.currentRunRate, 0.01f)
        assertEquals(3.0f, test.requiredRunRate, 0.01f)
    }

    @Test
    fun broadcastOutputFileSanitizesPathTraversalCharacters() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val exportFile = CricketBroadcastExporter.createOutputFile(context, "../../evil/match name:1")
        val expectedParent = File(context.filesDir, "cricket_exports").canonicalPath
        assertEquals(expectedParent, exportFile.parentFile?.canonicalPath)
        assertTrue(exportFile.name.startsWith("cricket_broadcast_"))
        assertTrue(exportFile.name.endsWith(".mp4"))
        assertFalse(exportFile.name.contains(".."))
        assertFalse(exportFile.name.contains("/"))
    }

    @Test
    fun zeroFabricatedDefaultsInvariantHoldsAcrossAllCricketModels() {
        val match = CricketMatchProject(matchId = "m_inv", matchTitle = "", teamHome = "", teamAway = "")
        val batting = BattingAnalysisSession(matchId = match.matchId, playerId = "")
        val bowling = BowlingAnalysisSession(matchId = match.matchId, playerId = "")
        val tracking = SmartTrackingSession(matchId = match.matchId)
        val broadcast = BroadcastProductionProject(matchId = match.matchId)

        assertTrue(batting.smartObservations.isEmpty())
        assertTrue(bowling.smartObservations.isEmpty())
        assertFalse("No automated detector is connected; default must be false", tracking.isAutoDetectionEnabled)
        assertTrue(broadcast.graphicsLibrary.isEmpty())
        assertTrue(broadcast.commentaryLog.isEmpty())
        assertTrue(BroadcastProductionProject.defaultGraphics().isEmpty())

        val serialized = "${match.matchTitle} ${match.teamHome} ${match.teamAway}"
        assertFalse(serialized.contains("Babar"))
        assertFalse(serialized.contains("Shaheen"))
        assertFalse(serialized.contains("Rizwan"))
    }

    @Test
    fun validateMediaUriRejectsEmptyMalformedAndMissingFileUris() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        try {
            val repo = CricketProRepository(db.cricketDao(), context = context, ioDispatcher = Dispatchers.Unconfined)
            assertTrue(repo.validateMediaUri(null) is CricketMediaValidationState.Empty)
            assertTrue(repo.validateMediaUri("   ") is CricketMediaValidationState.Empty)
            assertTrue(repo.validateMediaUri("not-a-valid-uri") is CricketMediaValidationState.MissingOrUnreadable)
            assertTrue(repo.validateMediaUri("file:///nonexistent/missing_clip.mp4") is CricketMediaValidationState.MissingOrUnreadable)
        } finally {
            db.close()
        }
    }

    @Test
    fun fullSevenStageCricketProPersistenceAndCascadeDeleteWorkCleanly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        try {
            val repo = CricketProRepository(db.cricketDao(), context = context, ioDispatcher = Dispatchers.Unconfined)
            val match = CricketMatchProject(matchId = "m_e2e", matchTitle = "E2E Match", teamHome = "Club A", teamAway = "Club B")
            repo.saveMatch(match)
            repo.savePlayer(CricketPlayerProfile(playerId = "p_e2e", playerName = "Player One", role = PlayerRole.ALL_ROUNDER), match.matchId)

            repo.saveBattingSession(BattingAnalysisSession(sessionId = "bat_e2e", matchId = match.matchId, playerId = "p_e2e"))
            repo.saveBowlingSession(BowlingAnalysisSession(sessionId = "bwl_e2e", matchId = match.matchId, playerId = "p_e2e"))
            repo.saveTacticalSession(
                MatchTacticalSession(
                    sessionId = "tac_e2e",
                    matchId = match.matchId,
                    wagonWheelEntries = listOf(WagonWheelEntry(batterName = "Player One", angleDegrees = 30f, runs = 4, shotType = "Drive", outcome = "Boundary")),
                    matchEvents = listOf(MatchEventEntry(overNumber = 1, eventDescription = "First four", eventType = "BOUNDARY"))
                )
            )
            repo.saveTrackingSession(
                SmartTrackingSession(
                    sessionId = "trk_e2e",
                    matchId = match.matchId,
                    playerTracks = listOf(PlayerTrackPoint(timestampMs = 100L, playerId = "p_e2e", playerName = "Player One", leftNorm = 0.1f, topNorm = 0.1f, rightNorm = 0.3f, bottomNorm = 0.5f, isManualCorrection = true)),
                    ballTrajectory = listOf(BallTrackPoint(timestampMs = 150L, xNorm = 0.5f, yNorm = 0.5f, isManualMarked = true)),
                    isAutoDetectionEnabled = false
                ),
                mediaUri = "content://media/e2e.mp4"
            )
            repo.saveAdvancedSession(
                AdvancedCricketAnalysisSession(sessionId = "adv_e2e", matchId = match.matchId, playerId = "p_e2e", sessionTitle = "E2E Review"),
                primaryMediaUri = "content://media/e2e_a.mp4",
                comparisonMediaUri = "content://media/e2e_b.mp4"
            )
            repo.saveBroadcastProject(
                BroadcastProductionProject(projectId = "bpp_e2e", matchId = match.matchId, projectTitle = "E2E Broadcast"),
                mediaUri = "content://media/e2e_bc.mp4"
            )
            repo.saveExportRecord(
                CricketExportRecordEntity(
                    exportId = "exp_e2e",
                    broadcastId = "bpp_e2e",
                    outputUri = "file:///exports/e2e.mp4",
                    durationMs = 5000L,
                    resolution = "1280x720",
                    validated = true
                )
            )

            // Confirm all records exist before deleting match
            assertEquals(1, repo.observeAllMatches().first().size)
            assertEquals(1, repo.observeBattingSessions(match.matchId).first().size)
            assertEquals(1, repo.observeBowlingSessions(match.matchId).first().size)
            assertEquals(1, repo.observeAdvancedSessions(match.matchId).first().size)
            assertEquals("content://media/e2e.mp4", repo.getTrackingMediaUri(match.matchId))
            assertEquals("content://media/e2e_a.mp4" to "content://media/e2e_b.mp4", repo.getAnalysisMediaUris("adv_e2e"))
            assertEquals("content://media/e2e_bc.mp4", repo.getBroadcastMediaUri(match.matchId))

            // Delete match -> child sessions cascade delete, export record remains with SET_NULL broadcastId
            repo.deleteMatch(match.matchId)
            assertTrue(repo.observeAllMatches().first().isEmpty())
            assertTrue(repo.observeBattingSessions(match.matchId).first().isEmpty())
            assertTrue(repo.observeBowlingSessions(match.matchId).first().isEmpty())
            assertTrue(repo.observeAdvancedSessions(match.matchId).first().isEmpty())
            assertNull(repo.observeTacticalSession(match.matchId).first())
            assertNull(repo.observeTrackingSession(match.matchId).first())
            assertNull(repo.observeBroadcastProject(match.matchId).first())

            val exportsAfterDelete = repo.observeExportRecords().first()
            assertEquals(1, exportsAfterDelete.size)
            assertNull(exportsAfterDelete.first().broadcastId)
        } finally {
            db.close()
        }
    }
}
