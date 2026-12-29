package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.domain.db.CricketExportRecordEntity
import com.example.domain.db.DatabaseMigrations
import com.example.domain.model.AdvancedCricketAnalysisSession
import com.example.domain.model.AdvancedCricketAnnotation
import com.example.domain.model.BallTrackPoint
import com.example.domain.model.BattingAnalysisSession
import com.example.domain.model.BattingAnnotationItem
import com.example.domain.model.BattingTechniqueConfig
import com.example.domain.model.BowlingActionType
import com.example.domain.model.BowlingAnalysisSession
import com.example.domain.model.BowlingAnnotationItem
import com.example.domain.model.BroadcastCommentaryEntry
import com.example.domain.model.BroadcastGraphicItem
import com.example.domain.model.BroadcastProductionProject
import com.example.domain.model.BroadcastScoreboardModel
import com.example.domain.model.CricketCalibrationConfig
import com.example.domain.model.CricketMatchFormat
import com.example.domain.model.CricketMatchProject
import com.example.domain.model.CricketMatchType
import com.example.domain.model.CricketPlayerProfile
import com.example.domain.model.FieldPositionItem
import com.example.domain.model.MatchEventEntry
import com.example.domain.model.MatchFormatType
import com.example.domain.model.MatchTacticalSession
import com.example.domain.model.PitchMapEntry
import com.example.domain.model.PlayerRole
import com.example.domain.model.PlayerTrackPoint
import com.example.domain.model.ShotClassificationType
import com.example.domain.model.SmartTrackingSession
import com.example.domain.model.WagonWheelEntry
import com.example.domain.repository.CricketMediaValidationState
import com.example.domain.repository.CricketProRepository
import com.example.ui.viewmodel.CricketProViewModel
import com.example.ui.viewmodel.CricketProViewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CricketProRepositoryTest {

    private fun openDb(context: Context, dbFile: File): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .openHelperFactory(FrameworkSQLiteOpenHelperFactory())
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

    private fun cleanupDb(dbFile: File) {
        dbFile.delete()
        File("${dbFile.path}-wal").delete()
        File("${dbFile.path}-shm").delete()
    }

    @Test
    fun `all Cricket Pro entities persist across database close and reopen`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "cricket_repo_durability_${System.nanoTime()}.db")
        try {
            val db1 = openDb(context, dbFile)
            val repo1 = CricketProRepository(db1.cricketDao(), context, Dispatchers.Unconfined)

            val match = CricketMatchProject(
                matchId = "m1",
                matchTitle = "Club Championship Final",
                teamHome = "North XI",
                teamAway = "South XI",
                matchDate = "2026-12-20",
                format = CricketMatchFormat.ODI,
                venue = "City Ground",
                matchType = CricketMatchType.OFFICIAL,
                videoSources = listOf("content://media/video/101"),
                playerIds = listOf("p1", "p2"),
                analysisNotes = "Verified footage only."
            )
            val player = CricketPlayerProfile(
                playerId = "p1",
                playerName = "Batter One",
                role = PlayerRole.BATSMAN,
                battingStyle = "Left-hand Bat",
                bowlingStyle = "Right-arm Off Spin",
                avatarUri = "",
                notes = "Opening batter"
            )
            val batting = BattingAnalysisSession(
                sessionId = "bat1",
                matchId = "m1",
                playerId = "p1",
                videoUriString = "content://media/video/101",
                comparisonVideoUriString = "content://media/video/102",
                classification = ShotClassificationType.PULL,
                technique = BattingTechniqueConfig(stanceNotes = "Open stance", shotDirection = "Mid-Wicket"),
                annotations = listOf(
                    BattingAnnotationItem(id = "bann1", type = "Angle", label = "Head tilt", colorHex = "#00E5FF", timestampMs = 1250L, notes = "Steady eyes")
                ),
                smartObservations = listOf("Manual coach note: early trigger movement"),
                coachNotes = "Keep hands closer"
            )
            val bowling = BowlingAnalysisSession(
                sessionId = "bowl1",
                matchId = "m1",
                playerId = "p1",
                videoUriString = "content://media/video/103",
                actionType = BowlingActionType.OFF_SPIN,
                annotations = listOf(
                    BowlingAnnotationItem(id = "bwann1", type = "ReleaseArc", label = "Release", colorHex = "#FF4081", timestampMs = 2200L, notes = "High seam")
                ),
                smartObservations = listOf("Manual observation: repeatable gather"),
                coachNotes = "Drive through crease"
            )
            val advanced = AdvancedCricketAnalysisSession(
                sessionId = "adv1",
                matchId = "m1",
                playerId = "p1",
                sessionTitle = "Release Mechanics Review",
                discipline = "Bowling",
                calibration = CricketCalibrationConfig(referenceLengthMeters = 20.12f, referencePixels = 512f, isCalibrated = true),
                annotations = listOf(
                    AdvancedCricketAnnotation(id = "aann1", type = "Arrow", timestampMs = 3100L, label = "Arm line", strokeWidth = 6f, notes = "Manual check")
                ),
                bookmarks = listOf(1000L, 3100L),
                coachNotes = "Calibrated from popping crease"
            )
            val tactical = MatchTacticalSession(
                sessionId = "tac1",
                matchId = "m1",
                fielders = listOf(FieldPositionItem(id = "f1", name = "Mid-Off", xNorm = 0.6f, yNorm = 0.25f)),
                wagonWheelEntries = listOf(
                    WagonWheelEntry(id = "w1", batterName = "Batter One", angleDegrees = 135f, runs = 4, shotType = "Drive", outcome = "Boundary")
                ),
                pitchMapEntries = listOf(
                    PitchMapEntry(id = "pm1", bowlerName = "Bowler Two", pitchX = 0.45f, pitchY = 0.65f, lineCategory = "Off Stump", lengthCategory = "Good Length", outcome = "Dot")
                ),
                matchEvents = listOf(
                    MatchEventEntry(id = "me1", overNumber = 4, eventDescription = "Cover drive for four", eventType = "BOUNDARY")
                )
            )
            val tracking = SmartTrackingSession(
                sessionId = "trk1",
                matchId = "m1",
                playerTracks = listOf(
                    PlayerTrackPoint(frameId = "pf1", timestampMs = 500L, playerId = "p1", playerName = "Batter One", leftNorm = 0.2f, topNorm = 0.3f, rightNorm = 0.4f, bottomNorm = 0.7f, isManualCorrection = true)
                ),
                ballTrajectory = listOf(
                    BallTrackPoint(frameId = "bf1", timestampMs = 600L, xNorm = 0.5f, yNorm = 0.55f, confidence = 1.0f, isManualMarked = true)
                ),
                isAutoDetectionEnabled = false
            )
            val broadcast = BroadcastProductionProject(
                projectId = "bc1",
                matchId = "m1",
                projectTitle = "Finals Broadcast",
                scoreboard = BroadcastScoreboardModel(
                    teamHome = "North XI",
                    teamAway = "South XI",
                    battingTeam = "North XI",
                    runs = 84,
                    wickets = 2,
                    overs = 12,
                    ballsInCurrentOver = 3,
                    targetScore = 150,
                    format = MatchFormatType.T20,
                    innings = 2,
                    batsman1 = "Batter One",
                    currentBowler = "Bowler Two"
                ),
                graphicsLibrary = listOf(
                    BroadcastGraphicItem(id = "g1", title = "Match Intro", type = "Opening Title", subtitle = "North vs South", durationSeconds = 6, animationType = "Fade In")
                ),
                commentaryLog = listOf(
                    BroadcastCommentaryEntry(id = "c1", timestampMs = 4500L, overNumber = "12.3", commentaryText = "Driven past mid-off.", eventType = "BOUNDARY")
                )
            )
            val exportRecord = CricketExportRecordEntity(
                exportId = "cexp1",
                broadcastId = "bc1",
                outputUri = "file:///storage/cricket_final.mp4",
                durationMs = 12000L,
                resolution = "1080p",
                validated = true,
                createdAtMs = 1710000100L
            )

            repo1.saveMatch(match)
            repo1.savePlayer(player, matchId = "m1")
            repo1.saveBattingSession(batting)
            repo1.saveBowlingSession(bowling)
            repo1.saveAdvancedSession(advanced, primaryMediaUri = "content://media/video/103")
            repo1.saveTacticalSession(tactical)
            repo1.saveTrackingSession(tracking, mediaUri = "content://media/video/101", trackingMode = "MANUAL")
            repo1.saveBroadcastProject(broadcast, mediaUri = "content://media/video/101")
            repo1.saveExportRecord(exportRecord)

            // Simulate full app process restart by closing and reopening DB from disk
            db1.close()
            val db2 = openDb(context, dbFile)
            val repo2 = CricketProRepository(db2.cricketDao(), context, Dispatchers.Unconfined)

            val reloadedMatch = repo2.getMatchById("m1")
            assertNotNull(reloadedMatch)
            assertEquals("Club Championship Final", reloadedMatch!!.matchTitle)
            assertEquals(CricketMatchFormat.ODI, reloadedMatch.format)
            assertEquals(listOf("content://media/video/101"), reloadedMatch.videoSources)

            val reloadedPlayers = repo2.observePlayersForMatch("m1").first()
            assertEquals(1, reloadedPlayers.size)
            assertEquals("Batter One", reloadedPlayers[0].playerName)

            val reloadedBat = repo2.observeBattingSessions("m1").first()
            assertEquals(1, reloadedBat.size)
            assertEquals(ShotClassificationType.PULL, reloadedBat[0].classification)
            assertEquals("Open stance", reloadedBat[0].technique.stanceNotes)
            assertEquals(1, reloadedBat[0].annotations.size)
            assertEquals("Head tilt", reloadedBat[0].annotations[0].label)

            val reloadedBowl = repo2.observeBowlingSessions("m1").first()
            assertEquals(1, reloadedBowl.size)
            assertEquals(BowlingActionType.OFF_SPIN, reloadedBowl[0].actionType)
            assertEquals(1, reloadedBowl[0].annotations.size)

            val reloadedAdv = repo2.observeAdvancedSessions("m1").first()
            assertEquals(1, reloadedAdv.size)
            assertTrue(reloadedAdv[0].calibration.isCalibrated)
            assertEquals(512f, reloadedAdv[0].calibration.referencePixels, 0.01f)
            assertEquals(listOf(1000L, 3100L), reloadedAdv[0].bookmarks)
            assertEquals(6f, reloadedAdv[0].annotations[0].strokeWidth, 0.01f)

            val reloadedTac = repo2.observeTacticalSession("m1").first()
            assertNotNull(reloadedTac)
            assertEquals(1, reloadedTac!!.fielders.size)
            assertEquals(4, reloadedTac.wagonWheelEntries[0].runs)
            assertEquals("Good Length", reloadedTac.pitchMapEntries[0].lengthCategory)
            assertEquals("BOUNDARY", reloadedTac.matchEvents[0].eventType)

            val reloadedTrk = repo2.observeTrackingSession("m1").first()
            assertNotNull(reloadedTrk)
            assertEquals(1, reloadedTrk!!.playerTracks.size)
            assertEquals(1, reloadedTrk.ballTrajectory.size)
            assertEquals(false, reloadedTrk.isAutoDetectionEnabled)

            val reloadedBc = repo2.observeBroadcastProject("m1").first()
            assertNotNull(reloadedBc)
            assertEquals(84, reloadedBc!!.scoreboard.runs)
            assertEquals("12.3", reloadedBc.scoreboard.formattedOvers)
            assertEquals(1, reloadedBc.graphicsLibrary.size)
            assertEquals(1, reloadedBc.commentaryLog.size)

            val reloadedExp = repo2.observeExportRecords().first()
            assertEquals(1, reloadedExp.size)
            assertEquals("file:///storage/cricket_final.mp4", reloadedExp[0].outputUri)
            assertTrue(reloadedExp[0].validated)

            db2.close()
        } finally {
            cleanupDb(dbFile)
        }
    }

    @Test
    fun `deleting match cascades sessions and annotations while preserving player and export records with null FKs`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "cricket_fk_cascade_${System.nanoTime()}.db")
        try {
            val db = openDb(context, dbFile)
            val repo = CricketProRepository(db.cricketDao(), context, Dispatchers.Unconfined)

            repo.saveMatch(CricketMatchProject(matchId = "m_del", matchTitle = "Temp Match", teamHome = "A", teamAway = "B"))
            repo.savePlayer(CricketPlayerProfile(playerId = "p_keep", playerName = "Keep Me"), matchId = "m_del")
            repo.saveBattingSession(
                BattingAnalysisSession(
                    sessionId = "s_del",
                    matchId = "m_del",
                    playerId = "p_keep",
                    annotations = listOf(BattingAnnotationItem(id = "a_del", label = "Remove me"))
                )
            )
            repo.saveTacticalSession(MatchTacticalSession(sessionId = "t_del", matchId = "m_del"))
            repo.saveTrackingSession(SmartTrackingSession(sessionId = "k_del", matchId = "m_del"))
            repo.saveBroadcastProject(BroadcastProductionProject(projectId = "b_del", matchId = "m_del"))
            repo.saveExportRecord(CricketExportRecordEntity(exportId = "e_keep", broadcastId = "b_del", outputUri = "file:///kept.mp4"))

            repo.deleteMatch("m_del")

            assertNull(repo.getMatchById("m_del"))
            assertTrue(repo.observeBattingSessions("m_del").first().isEmpty())
            assertTrue(db.cricketDao().getAnnotationsForSession("s_del").isEmpty())
            assertNull(repo.observeTacticalSession("m_del").first())
            assertNull(repo.observeTrackingSession("m_del").first())
            assertNull(repo.observeBroadcastProject("m_del").first())

            val keptPlayers = repo.observeAllPlayers().first()
            assertEquals(1, keptPlayers.size)
            assertNull(db.cricketDao().getPlayerById("p_keep")?.matchId)

            val keptExports = repo.observeExportRecords().first()
            assertEquals(1, keptExports.size)
            assertNull(keptExports[0].broadcastId)

            db.close()
        } finally {
            cleanupDb(dbFile)
        }
    }

    @Test
    fun `validateMediaUri distinguishes empty and unreadable URIs safely`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = CricketProRepository(db.cricketDao(), context, Dispatchers.Unconfined)
            assertEquals(CricketMediaValidationState.Empty, repo.validateMediaUri(""))
            assertEquals(CricketMediaValidationState.Empty, repo.validateMediaUri(null))
            val missing = repo.validateMediaUri("content://com.nonexistent.provider/missing_video.mp4")
            assertTrue("Expected MissingOrUnreadable state for invalid URI, got $missing", missing is CricketMediaValidationState.MissingOrUnreadable)
        } finally {
            db.close()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `CricketProViewModel exposes saved match and handles active match deletion`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        try {
            val repo = CricketProRepository(db.cricketDao(), context, dispatcher)
            val vm = CricketProViewModelFactory(repo).create(CricketProViewModel::class.java)

            vm.saveMatch(CricketMatchProject(matchId = "vm_m1", matchTitle = "VM Test Match", teamHome = "East", teamAway = "West"))
            vm.selectActiveMatch("vm_m1")
            advanceUntilIdle()

            assertEquals("vm_m1", vm.activeMatchId.value)
            assertEquals("VM Test Match", repo.getMatchById("vm_m1")?.matchTitle)

            vm.deleteMatch("vm_m1")
            advanceUntilIdle()

            assertNull(vm.activeMatchId.value)
            assertNull(repo.getMatchById("vm_m1"))
            assertNull(vm.lastError.value)
        } finally {
            Dispatchers.resetMain()
            db.close()
        }
    }
}
