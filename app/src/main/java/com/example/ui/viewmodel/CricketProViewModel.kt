package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.db.CricketExportRecordEntity
import com.example.domain.model.AdvancedCricketAnalysisSession
import com.example.domain.model.BattingAnalysisSession
import com.example.domain.model.BowlingAnalysisSession
import com.example.domain.model.BroadcastProductionProject
import com.example.domain.model.CricketMatchProject
import com.example.domain.model.CricketPlayerProfile
import com.example.domain.model.MatchTacticalSession
import com.example.domain.model.SmartTrackingSession
import com.example.domain.repository.CricketMediaValidationState
import com.example.domain.repository.CricketProRepositoryInterface
import com.example.engine.MediaPersistResult
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Real outcome of an asynchronous Cricket Pro database write/delete operation.
 */
sealed class CricketSaveStatus {
    data object Idle : CricketSaveStatus()
    data class Saved(val message: String, val eventId: Long) : CricketSaveStatus()
    data class Failed(val message: String, val eventId: Long) : CricketSaveStatus()
}

/**
 * Shared ViewModel for Cricket Pro persistence (Stages 10.1–10.7).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CricketProViewModel(
    private val repository: CricketProRepositoryInterface
) : ViewModel() {

    private val saveEventSeq = AtomicLong(0L)

    private val _activeMatchId = MutableStateFlow<String?>(null)
    val activeMatchId: StateFlow<String?> = _activeMatchId.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _saveStatus = MutableStateFlow<CricketSaveStatus>(CricketSaveStatus.Idle)
    val saveStatus: StateFlow<CricketSaveStatus> = _saveStatus.asStateFlow()

    private val _mediaValidationState = MutableStateFlow<CricketMediaValidationState>(CricketMediaValidationState.Empty)
    val mediaValidationState: StateFlow<CricketMediaValidationState> = _mediaValidationState.asStateFlow()

    val matches: StateFlow<List<CricketMatchProject>> = repository.observeAllMatches()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val players: StateFlow<List<CricketPlayerProfile>> = repository.observeAllPlayers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val battingSessions: StateFlow<List<BattingAnalysisSession>> = _activeMatchId
        .flatMapLatest { id -> if (id.isNullOrBlank()) flowOf(emptyList()) else repository.observeBattingSessions(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bowlingSessions: StateFlow<List<BowlingAnalysisSession>> = _activeMatchId
        .flatMapLatest { id -> if (id.isNullOrBlank()) flowOf(emptyList()) else repository.observeBowlingSessions(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val advancedSessions: StateFlow<List<AdvancedCricketAnalysisSession>> = _activeMatchId
        .flatMapLatest { id -> if (id.isNullOrBlank()) flowOf(emptyList()) else repository.observeAdvancedSessions(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tacticalSession: StateFlow<MatchTacticalSession?> = _activeMatchId
        .flatMapLatest { id -> if (id.isNullOrBlank()) flowOf(null) else repository.observeTacticalSession(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val trackingSession: StateFlow<SmartTrackingSession?> = _activeMatchId
        .flatMapLatest { id -> if (id.isNullOrBlank()) flowOf(null) else repository.observeTrackingSession(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val broadcastProject: StateFlow<BroadcastProductionProject?> = _activeMatchId
        .flatMapLatest { id -> if (id.isNullOrBlank()) flowOf(null) else repository.observeBroadcastProject(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val exportRecords: StateFlow<List<CricketExportRecordEntity>> = repository.observeExportRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectActiveMatch(matchId: String?) {
        _activeMatchId.value = matchId?.ifBlank { null }
    }

    fun clearError() {
        _lastError.value = null
    }

    fun clearSaveStatus() {
        _saveStatus.value = CricketSaveStatus.Idle
    }

    fun saveMatch(match: CricketMatchProject, primaryMediaUri: String = match.videoSources.firstOrNull().orEmpty()) {
        runRepositoryAction("Failed to save match project", "Match project saved to database.") {
            repository.saveMatch(match, primaryMediaUri)
        }
    }

    fun deleteMatch(matchId: String) {
        runRepositoryAction("Failed to delete match project", "Match project deleted.") {
            repository.deleteMatch(matchId)
            if (_activeMatchId.value == matchId) {
                _activeMatchId.value = null
            }
        }
    }

    fun savePlayer(player: CricketPlayerProfile, matchId: String? = _activeMatchId.value) {
        runRepositoryAction("Failed to save player profile", "Player profile saved to database.") {
            repository.savePlayer(player, matchId)
        }
    }

    fun deletePlayer(playerId: String) {
        runRepositoryAction("Failed to delete player profile", "Player profile deleted.") {
            repository.deletePlayer(playerId)
        }
    }

    fun saveBattingSession(session: BattingAnalysisSession) {
        runRepositoryAction("Failed to save batting analysis session", "Batting session saved to database.") {
            repository.saveBattingSession(session)
        }
    }

    fun saveBowlingSession(session: BowlingAnalysisSession) {
        runRepositoryAction("Failed to save bowling analysis session", "Bowling session saved to database.") {
            repository.saveBowlingSession(session)
        }
    }

    fun saveAdvancedSession(
        session: AdvancedCricketAnalysisSession,
        primaryMediaUri: String = "",
        comparisonMediaUri: String = ""
    ) {
        runRepositoryAction("Failed to save advanced analysis session", "Analysis session saved to database.") {
            repository.saveAdvancedSession(session, primaryMediaUri, comparisonMediaUri)
        }
    }

    fun deleteAnalysisSession(sessionId: String) {
        runRepositoryAction("Failed to delete analysis session", "Analysis session deleted.") {
            repository.deleteAnalysisSession(sessionId)
        }
    }

    fun saveTacticalSession(session: MatchTacticalSession) {
        runRepositoryAction("Failed to save tactical session", "Tactical session saved to database.") {
            repository.saveTacticalSession(session)
        }
    }

    fun saveTrackingSession(
        session: SmartTrackingSession,
        mediaUri: String = "",
        trackingMode: String = "MANUAL"
    ) {
        runRepositoryAction("Failed to save tracking session", "Tracking session saved to database.") {
            repository.saveTrackingSession(session, mediaUri, trackingMode)
        }
    }

    fun saveBroadcastProject(project: BroadcastProductionProject, mediaUri: String = "") {
        runRepositoryAction("Failed to save broadcast project", "Broadcast project saved to database.") {
            repository.saveBroadcastProject(project, mediaUri)
        }
    }

    suspend fun saveBroadcastProjectAndWait(
        project: BroadcastProductionProject,
        mediaUri: String = ""
    ): Boolean {
        return try {
            _lastError.value = null
            repository.saveBroadcastProject(project, mediaUri)
            _saveStatus.value = CricketSaveStatus.Saved(
                message = "Broadcast project saved to database.",
                eventId = saveEventSeq.incrementAndGet()
            )
            true
        } catch (e: Exception) {
            val msg = "Failed to save broadcast project: ${e.localizedMessage ?: e.javaClass.simpleName}"
            _lastError.value = msg
            _saveStatus.value = CricketSaveStatus.Failed(
                message = msg,
                eventId = saveEventSeq.incrementAndGet()
            )
            false
        }
    }

    suspend fun getTrackingMediaUri(matchId: String): String =
        runCatching { repository.getTrackingMediaUri(matchId) }.getOrDefault("")

    suspend fun getAnalysisMediaUris(sessionId: String): Pair<String, String> =
        runCatching { repository.getAnalysisMediaUris(sessionId) }.getOrDefault("" to "")

    suspend fun getBroadcastMediaUri(matchId: String): String =
        runCatching { repository.getBroadcastMediaUri(matchId) }.getOrDefault("")

    fun saveExportRecord(record: CricketExportRecordEntity) {
        runRepositoryAction("Failed to save export record", "Export record saved to database.") {
            repository.saveExportRecord(record)
        }
    }

    fun deleteExportRecord(exportId: String) {
        runRepositoryAction("Failed to delete export record", "Export record deleted.") {
            repository.deleteExportRecord(exportId)
        }
    }

    suspend fun validateMediaUriDirect(uriString: String?): CricketMediaValidationState =
        try {
            repository.validateMediaUri(uriString)
        } catch (e: Exception) {
            CricketMediaValidationState.MissingOrUnreadable(
                uriString = uriString.orEmpty(),
                status = com.example.engine.MediaUriStatus.INVALID_URI,
                reason = e.localizedMessage ?: "Failed to validate media URI"
            )
        }

    fun tryTakePersistableReadPermission(uri: android.net.Uri): Boolean =
        repository.tryTakePersistableReadPermission(uri)

    suspend fun persistOrCopyMediaUri(
        uri: android.net.Uri,
        preferredSubdir: String = "cricket"
    ): MediaPersistResult =
        try {
            repository.persistOrCopyMediaUri(uri, preferredSubdir)
        } catch (e: Exception) {
            MediaPersistResult(
                effectiveUri = uri,
                isPersisted = false,
                copiedToAppStorage = false,
                warningMessage = e.localizedMessage ?: "Failed to persist media access."
            )
        }

    fun validateMediaUri(uriString: String?) {
        viewModelScope.launch {
            _mediaValidationState.value = try {
                repository.validateMediaUri(uriString)
            } catch (e: Exception) {
                _lastError.value = e.localizedMessage ?: "Failed to validate media URI"
                CricketMediaValidationState.Empty
            }
        }
    }

    private fun runRepositoryAction(
        errorPrefix: String,
        successMessage: String? = null,
        block: suspend () -> Unit
    ) {
        viewModelScope.launch {
            try {
                _lastError.value = null
                block()
                if (successMessage != null) {
                    _saveStatus.value = CricketSaveStatus.Saved(
                        message = successMessage,
                        eventId = saveEventSeq.incrementAndGet()
                    )
                }
            } catch (e: Exception) {
                val msg = "$errorPrefix: ${e.localizedMessage ?: e.javaClass.simpleName}"
                _lastError.value = msg
                _saveStatus.value = CricketSaveStatus.Failed(
                    message = msg,
                    eventId = saveEventSeq.incrementAndGet()
                )
            }
        }
    }
}

class CricketProViewModelFactory(
    private val repository: CricketProRepositoryInterface
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CricketProViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return CricketProViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
