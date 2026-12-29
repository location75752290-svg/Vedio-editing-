package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.domain.db.CricketExportRecordEntity
import com.example.domain.model.AdvancedCricketAnalysisSession
import com.example.domain.model.AdvancedCricketAnnotation
import com.example.domain.model.BattingAnalysisSession
import com.example.domain.model.BattingAnnotationItem
import com.example.domain.model.BowlingAnalysisSession
import com.example.domain.model.BowlingAnnotationItem
import com.example.domain.model.BroadcastProductionProject
import com.example.domain.model.CricketMatchProject
import com.example.domain.model.CricketPlayerProfile
import com.example.domain.model.MatchTacticalSession
import com.example.domain.model.SmartTrackingSession
import com.example.domain.repository.CricketMediaValidationState
import com.example.domain.repository.CricketProRepository
import com.example.domain.repository.CricketProRepositoryInterface
import com.example.ui.viewmodel.CricketProViewModel
import com.example.ui.viewmodel.CricketSaveStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase H verification tests:
 * - D-A4: CricketProViewModel exposes honest SaveStatus (Saved vs Failed) only after DB op finishes.
 * - D-A5: Multi-step analysis session + annotation saves run inside Room transaction wrapper.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CricketPhaseHTest {

    private val mainDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun analysisSessionSavesExecuteInsideTransactionWrapper() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        try {
            var txCount = 0
            val repo = CricketProRepository(
                cricketDao = db.cricketDao(),
                context = context,
                ioDispatcher = Dispatchers.Unconfined,
                runInTransaction = { block ->
                    txCount++
                    block()
                }
            )
            repo.saveMatch(CricketMatchProject(matchId = "m_tx", matchTitle = "TX Match", teamHome = "Alpha", teamAway = "Beta"))
            repo.saveBattingSession(
                BattingAnalysisSession(
                    sessionId = "bat_tx",
                    matchId = "m_tx",
                    playerId = "",
                    annotations = listOf(BattingAnnotationItem(type = "Line", label = "Head", notes = "Steady"))
                )
            )
            repo.saveBowlingSession(
                BowlingAnalysisSession(
                    sessionId = "bowl_tx",
                    matchId = "m_tx",
                    playerId = "",
                    annotations = listOf(BowlingAnnotationItem(type = "Vector", label = "Arm", notes = "High"))
                )
            )
            repo.saveAdvancedSession(
                AdvancedCricketAnalysisSession(
                    sessionId = "adv_tx",
                    matchId = "m_tx",
                    playerId = "",
                    annotations = listOf(AdvancedCricketAnnotation(type = "Angle", timestampMs = 100L, label = "Elbow"))
                )
            )
            assertEquals("All 3 multi-step session saves must execute inside runInTransaction", 3, txCount)
        } finally {
            db.close()
        }
    }

    @Test
    fun viewModelEmitsFailedAndSavedStatusTruthfully() = runTest {
        var shouldFail = true
        val fakeRepo = object : CricketProRepositoryInterface {
            override fun observeAllMatches(): Flow<List<CricketMatchProject>> = flowOf(emptyList())
            override suspend fun getMatchById(matchId: String): CricketMatchProject? = null
            override suspend fun saveMatch(match: CricketMatchProject, primaryMediaUri: String) {
                if (shouldFail) throw IllegalStateException("Disk full")
            }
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
            override suspend fun saveBroadcastProject(project: BroadcastProductionProject, mediaUri: String) {}
            override suspend fun deleteBroadcastProject(broadcastId: String) {}
            override fun observeExportRecords(): Flow<List<CricketExportRecordEntity>> = flowOf(emptyList())
            override suspend fun saveExportRecord(record: CricketExportRecordEntity) {}
            override suspend fun deleteExportRecord(exportId: String) {}
            override fun tryTakePersistableReadPermission(uri: Uri): Boolean = false
            override suspend fun validateMediaUri(uriString: String?): CricketMediaValidationState = CricketMediaValidationState.Empty
        }

        val vm = CricketProViewModel(fakeRepo)
        assertEquals(CricketSaveStatus.Idle, vm.saveStatus.value)

        // Failure case
        vm.saveMatch(CricketMatchProject(matchId = "m1", matchTitle = "Fail Test", teamHome = "A", teamAway = "B"))
        advanceUntilIdle()
        val failed = vm.saveStatus.value
        assertTrue("Expected Failed status when repo throws", failed is CricketSaveStatus.Failed)
        assertTrue((failed as CricketSaveStatus.Failed).message.contains("Disk full"))
        assertNotNull(vm.lastError.value)

        // Clear and verify success case
        vm.clearSaveStatus()
        vm.clearError()
        assertEquals(CricketSaveStatus.Idle, vm.saveStatus.value)
        assertNull(vm.lastError.value)

        shouldFail = false
        vm.saveMatch(CricketMatchProject(matchId = "m2", matchTitle = "OK Test", teamHome = "A", teamAway = "B"))
        advanceUntilIdle()
        val saved = vm.saveStatus.value
        assertTrue("Expected Saved status when repo completes", saved is CricketSaveStatus.Saved)
        assertNull(vm.lastError.value)
    }
}
