package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.CricketExportRecordEntity
import com.example.domain.model.AdvancedCricketAnalysisSession
import com.example.domain.model.BattingAnalysisSession
import com.example.domain.model.BowlingAnalysisSession
import com.example.domain.model.BroadcastCommentaryEntry
import com.example.domain.model.BroadcastGraphicItem
import com.example.domain.model.BroadcastProductionProject
import com.example.domain.model.BroadcastScoreboardModel
import com.example.domain.model.CricketMatchProject
import com.example.domain.model.CricketPlayerProfile
import com.example.domain.model.MatchTacticalSession
import com.example.domain.model.SmartTrackingSession
import com.example.domain.repository.CricketMediaValidationState
import com.example.domain.repository.CricketProRepositoryInterface
import com.example.engine.CricketBroadcastExporter
import com.example.engine.CricketBroadcastOverlayOptions
import com.example.ui.viewmodel.CricketProViewModel
import com.example.ui.viewmodel.CricketSaveStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Phase J verification tests (D-A6):
 * - Portrait and narrow overlay bitmaps render at exact target dimensions without error.
 * - Commentary ticker renders independently when scoreboard is disabled.
 * - probeVideoDimensions safely falls back to 1280x720 for empty/invalid/missing URIs.
 * - saveBroadcastProjectAndWait guarantees Room write outcome before export/FK insert.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CricketPhaseJTest {

    private val mainDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleProject(): BroadcastProductionProject = BroadcastProductionProject(
        projectId = "bpp_j",
        matchId = "m_j",
        projectTitle = "Portrait Test Broadcast",
        scoreboard = BroadcastScoreboardModel(
            teamHome = "Strikers",
            teamAway = "Pacers",
            battingTeam = "Strikers",
            runs = 158,
            wickets = 4,
            overs = 17,
            ballsInCurrentOver = 2,
            targetScore = 190,
            batsman1 = "Very Long Batter Name One",
            batsman2 = "Very Long Batter Name Two",
            currentBowler = "Express Fast Bowler"
        ),
        graphicsLibrary = listOf(
            BroadcastGraphicItem(
                title = "Extremely Long Graphic Headline That Must Clamp Safely",
                type = "Lower-Third",
                subtitle = "Detailed subtitle text that should truncate cleanly on portrait videos"
            )
        ),
        commentaryLog = listOf(
            BroadcastCommentaryEntry(
                overNumber = "17.2",
                commentaryText = "Lofted straight back over long-on for a huge six!",
                eventType = "SIX"
            )
        )
    )

    @Test
    fun renderScoreboardOverlayBitmapSupportsPortraitDimensionsWithoutError() {
        val bmp = CricketBroadcastExporter.renderScoreboardOverlayBitmap(
            project = sampleProject(),
            width = 720,
            height = 1280,
            options = CricketBroadcastOverlayOptions(
                includeScoreboard = true,
                includeLowerThirdGraphic = true,
                includeCommentaryTicker = true
            )
        )
        assertEquals(720, bmp.width)
        assertEquals(1280, bmp.height)
        assertEquals(Bitmap.Config.ARGB_8888, bmp.config)
        bmp.recycle()
    }

    @Test
    fun renderScoreboardOverlayBitmapRendersCommentaryIndependentlyOfScoreboard() {
        val bmp = CricketBroadcastExporter.renderScoreboardOverlayBitmap(
            project = sampleProject(),
            width = 1280,
            height = 720,
            options = CricketBroadcastOverlayOptions(
                includeScoreboard = false,
                includeLowerThirdGraphic = false,
                includeCommentaryTicker = true
            )
        )
        var nonTransparentBottomPixels = 0
        for (x in 100 until 1180 step 20) {
            for (y in (bmp.height - 65) until bmp.height step 4) {
                if (Color.alpha(bmp.getPixel(x, y)) > 0) {
                    nonTransparentBottomPixels++
                }
            }
        }
        assertTrue("Commentary ticker pixels must be drawn even when scoreboard is hidden", nonTransparentBottomPixels > 0)
        bmp.recycle()
    }

    @Test
    fun probeVideoDimensionsFallsBackSafelyForMissingOrInvalidUris() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(1280 to 720, CricketBroadcastExporter.probeVideoDimensions(context, ""))
        assertEquals(1280 to 720, CricketBroadcastExporter.probeVideoDimensions(context, "file:///nonexistent/missing.mp4"))
        assertEquals(1280 to 720, CricketBroadcastExporter.probeVideoDimensions(context, "not a valid uri"))
    }

    @Test
    fun saveBroadcastProjectAndWaitReturnsOutcomeForExportOrdering() = runTest {
        var shouldFail = true
        val fakeRepo = object : CricketProRepositoryInterface {
            override fun observeAllMatches(): Flow<List<CricketMatchProject>> = flowOf(emptyList())
            override suspend fun getMatchById(matchId: String): CricketMatchProject? = null
            override suspend fun saveMatch(match: CricketMatchProject, primaryMediaUri: String) {}
            override suspend fun deleteMatch(matchId: String) {}
            override fun observeAllPlayers(): Flow<List<CricketPlayerProfile>> = flowOf(emptyList())
            override fun observePlayersForMatch(matchId: String): Flow<List<CricketPlayerProfile>> = flowOf(emptyList())
            override suspend fun savePlayer(player: CricketPlayerProfile, matchId: String?) {}
            override suspend fun deletePlayer(playerId: String) {}
            override fun observeBattingSessions(matchId: String): Flow<List<BattingAnalysisSession>> = flowOf(emptyList())
            override suspend fun saveBattingSession(session: BattingAnalysisSession) {}
            override fun observeBowlingSessions(matchId: String): Flow<List<BowlingAnalysisSession>> = flowOf(emptyList())
            override suspend fun saveBowlingSession(session: BowlingAnalysisSession) {}
            override fun observeAdvancedSessions(matchId: String): Flow<List<AdvancedCricketAnalysisSession>> = flowOf(emptyList())
            override suspend fun saveAdvancedSession(session: AdvancedCricketAnalysisSession, primaryMediaUri: String, comparisonMediaUri: String) {}
            override suspend fun deleteAnalysisSession(sessionId: String) {}
            override fun observeTacticalSession(matchId: String): Flow<MatchTacticalSession?> = flowOf(null)
            override suspend fun saveTacticalSession(session: MatchTacticalSession) {}
            override suspend fun deleteTacticalSession(tacticalId: String) {}
            override fun observeTrackingSession(matchId: String): Flow<SmartTrackingSession?> = flowOf(null)
            override suspend fun saveTrackingSession(session: SmartTrackingSession, mediaUri: String, trackingMode: String) {}
            override suspend fun deleteTrackingSession(trackingId: String) {}
            override fun observeBroadcastProject(matchId: String): Flow<BroadcastProductionProject?> = flowOf(null)
            override suspend fun saveBroadcastProject(project: BroadcastProductionProject, mediaUri: String) {
                if (shouldFail) throw IllegalStateException("DB write failed")
            }
            override suspend fun deleteBroadcastProject(broadcastId: String) {}
            override fun observeExportRecords(): Flow<List<CricketExportRecordEntity>> = flowOf(emptyList())
            override suspend fun saveExportRecord(record: CricketExportRecordEntity) {}
            override suspend fun deleteExportRecord(exportId: String) {}
            override fun tryTakePersistableReadPermission(uri: Uri): Boolean = false
            override suspend fun validateMediaUri(uriString: String?): CricketMediaValidationState = CricketMediaValidationState.Empty
        }

        val vm = CricketProViewModel(fakeRepo)
        val okWhenFail = vm.saveBroadcastProjectAndWait(sampleProject(), mediaUri = "")
        assertFalse(okWhenFail)
        assertTrue(vm.saveStatus.value is CricketSaveStatus.Failed)

        shouldFail = false
        val okWhenSuccess = vm.saveBroadcastProjectAndWait(sampleProject(), mediaUri = "")
        assertTrue(okWhenSuccess)
        assertTrue(vm.saveStatus.value is CricketSaveStatus.Saved)
    }
}
