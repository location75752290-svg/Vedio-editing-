package com.example.domain.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.domain.db.AppDatabase
import com.example.domain.db.CricketAnalysisSessionEntity
import com.example.domain.db.CricketAnnotationEntity
import com.example.domain.db.CricketBroadcastProjectEntity
import com.example.domain.db.CricketDao
import com.example.domain.db.CricketExportRecordEntity
import com.example.domain.db.CricketMatchEntity
import com.example.domain.db.CricketPlayerEntity
import com.example.domain.db.CricketTacticalSessionEntity
import com.example.domain.db.CricketTrackingSessionEntity
import com.example.domain.model.AdvancedCricketAnalysisSession
import com.example.domain.model.AdvancedCricketAnnotation
import com.example.domain.model.BallTrackPoint
import com.example.domain.model.BattingAnalysisSession
import com.example.domain.model.BattingAnnotationItem
import com.example.domain.model.BattingTechniqueConfig
import com.example.domain.model.BowlingActionType
import com.example.domain.model.BowlingAnalysisSession
import com.example.domain.model.BowlingAnnotationItem
import com.example.domain.model.BowlingTechniqueConfig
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
import com.example.domain.model.MatchTacticalSession
import com.example.domain.model.PitchMapEntry
import com.example.domain.model.PlayerRole
import com.example.domain.model.PlayerTrackPoint
import com.example.domain.model.ShotClassificationType
import com.example.domain.model.SmartTrackingSession
import com.example.domain.model.WagonWheelEntry
import com.example.engine.MediaPersistResult
import com.example.engine.MediaUriManager
import com.example.engine.MediaUriStatus
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Result of validating a persisted Cricket Pro media URI without crashing or faking success.
 */
sealed class CricketMediaValidationState {
    data object Empty : CricketMediaValidationState()
    data class Valid(val uriString: String) : CricketMediaValidationState()
    data class MissingOrUnreadable(
        val uriString: String,
        val status: MediaUriStatus,
        val reason: String
    ) : CricketMediaValidationState()
}

/**
 * Repository contract for Cricket Pro persistence (Stages 10.1–10.7).
 */
interface CricketProRepositoryInterface {
    fun observeAllMatches(): Flow<List<CricketMatchProject>>
    suspend fun getMatchById(matchId: String): CricketMatchProject?
    suspend fun saveMatch(match: CricketMatchProject, primaryMediaUri: String = match.videoSources.firstOrNull().orEmpty())
    suspend fun deleteMatch(matchId: String)

    fun observeAllPlayers(): Flow<List<CricketPlayerProfile>>
    fun observePlayersForMatch(matchId: String): Flow<List<CricketPlayerProfile>>
    suspend fun savePlayer(player: CricketPlayerProfile, matchId: String? = null)
    suspend fun deletePlayer(playerId: String)

    fun observeBattingSessions(matchId: String): Flow<List<BattingAnalysisSession>>
    suspend fun saveBattingSession(session: BattingAnalysisSession)

    fun observeBowlingSessions(matchId: String): Flow<List<BowlingAnalysisSession>>
    suspend fun saveBowlingSession(session: BowlingAnalysisSession)

    fun observeAdvancedSessions(matchId: String): Flow<List<AdvancedCricketAnalysisSession>>
    suspend fun saveAdvancedSession(session: AdvancedCricketAnalysisSession, primaryMediaUri: String = "", comparisonMediaUri: String = "")
    suspend fun deleteAnalysisSession(sessionId: String)

    fun observeTacticalSession(matchId: String): Flow<MatchTacticalSession?>
    suspend fun saveTacticalSession(session: MatchTacticalSession)
    suspend fun deleteTacticalSession(tacticalId: String)

    fun observeTrackingSession(matchId: String): Flow<SmartTrackingSession?>
    suspend fun saveTrackingSession(session: SmartTrackingSession, mediaUri: String = "", trackingMode: String = "MANUAL")
    suspend fun deleteTrackingSession(trackingId: String)

    fun observeBroadcastProject(matchId: String): Flow<BroadcastProductionProject?>
    suspend fun saveBroadcastProject(project: BroadcastProductionProject, mediaUri: String = "")
    suspend fun deleteBroadcastProject(broadcastId: String)

    fun observeExportRecords(): Flow<List<CricketExportRecordEntity>>
    suspend fun saveExportRecord(record: CricketExportRecordEntity)
    suspend fun deleteExportRecord(exportId: String)

    suspend fun getTrackingMediaUri(matchId: String): String = ""
    suspend fun getAnalysisMediaUris(sessionId: String): Pair<String, String> = "" to ""
    suspend fun getBroadcastMediaUri(matchId: String): String = ""

    fun tryTakePersistableReadPermission(uri: Uri): Boolean
    suspend fun persistOrCopyMediaUri(uri: Uri, preferredSubdir: String = "cricket"): MediaPersistResult =
        MediaPersistResult(
            effectiveUri = uri,
            isPersisted = tryTakePersistableReadPermission(uri),
            copiedToAppStorage = false,
            warningMessage = null
        )
    suspend fun validateMediaUri(uriString: String?): CricketMediaValidationState
}

/**
 * Room-backed Cricket Pro repository using additive schema v7 tables and existing [MediaUriManager].
 */
class CricketProRepository(
    private val cricketDao: CricketDao,
    private val context: Context? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val gson: Gson = Gson(),
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit = { it() }
) : CricketProRepositoryInterface {

    constructor(context: Context) : this(
        cricketDao = AppDatabase.getDatabase(context.applicationContext).cricketDao(),
        context = context.applicationContext,
        runInTransaction = { block ->
            AppDatabase.getDatabase(context.applicationContext).withTransaction { block() }
        }
    )

    override fun observeAllMatches(): Flow<List<CricketMatchProject>> =
        cricketDao.observeAllMatches().map { list -> list.map(::toMatchModel) }

    override suspend fun getMatchById(matchId: String): CricketMatchProject? =
        withContext(ioDispatcher) { cricketDao.getMatchById(matchId)?.let(::toMatchModel) }

    override suspend fun saveMatch(match: CricketMatchProject, primaryMediaUri: String) =
        withContext(ioDispatcher) {
            val now = System.currentTimeMillis()
            val existing = cricketDao.getMatchById(match.matchId)
            cricketDao.upsertMatch(
                CricketMatchEntity(
                    matchId = match.matchId,
                    matchTitle = match.matchTitle,
                    teamHome = match.teamHome,
                    teamAway = match.teamAway,
                    matchDate = match.matchDate,
                    formatName = match.format.name,
                    venue = match.venue,
                    matchTypeName = match.matchType.name,
                    primaryMediaUri = primaryMediaUri,
                    videoSourcesJson = gson.toJson(match.videoSources),
                    playerIdsJson = gson.toJson(match.playerIds),
                    analysisNotes = match.analysisNotes,
                    createdAtMs = existing?.createdAtMs ?: now,
                    updatedAtMs = now
                )
            )
        }

    override suspend fun deleteMatch(matchId: String) = withContext(ioDispatcher) {
        cricketDao.deleteMatchById(matchId)
    }

    override fun observeAllPlayers(): Flow<List<CricketPlayerProfile>> =
        cricketDao.observeAllPlayers().map { list -> list.map(::toPlayerModel) }

    override fun observePlayersForMatch(matchId: String): Flow<List<CricketPlayerProfile>> =
        cricketDao.observePlayersForMatch(matchId).map { list -> list.map(::toPlayerModel) }

    override suspend fun savePlayer(player: CricketPlayerProfile, matchId: String?) =
        withContext(ioDispatcher) {
            cricketDao.upsertPlayer(
                CricketPlayerEntity(
                    playerId = player.playerId,
                    matchId = matchId,
                    playerName = player.playerName,
                    roleName = player.role.name,
                    battingStyle = player.battingStyle,
                    bowlingStyle = player.bowlingStyle,
                    avatarUri = player.avatarUri,
                    notes = player.notes,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }

    override suspend fun deletePlayer(playerId: String) = withContext(ioDispatcher) {
        cricketDao.deletePlayerById(playerId)
    }

    override fun observeBattingSessions(matchId: String): Flow<List<BattingAnalysisSession>> =
        cricketDao.observeAnalysisSessionsByDiscipline(matchId, DISCIPLINE_BATTING)
            .map { entities -> entities.map { toBattingSessionModel(it, cricketDao.getAnnotationsForSession(it.sessionId)) } }

    override suspend fun saveBattingSession(session: BattingAnalysisSession) =
        withContext(ioDispatcher) {
            runInTransaction {
                val now = System.currentTimeMillis()
                val existing = cricketDao.getAnalysisSessionById(session.sessionId)
                cricketDao.upsertAnalysisSession(
                    CricketAnalysisSessionEntity(
                        sessionId = session.sessionId,
                        matchId = session.matchId,
                        playerId = session.playerId.ifBlank { null },
                        discipline = DISCIPLINE_BATTING,
                        primaryMediaUri = session.videoUriString,
                        comparisonMediaUri = session.comparisonVideoUriString,
                        classificationOrAction = session.classification.name,
                        configJson = gson.toJson(session.technique),
                        manualObservationsJson = gson.toJson(session.smartObservations),
                        coachNotes = session.coachNotes,
                        createdAtMs = existing?.createdAtMs ?: now,
                        updatedAtMs = now
                    )
                )
                cricketDao.deleteAnnotationsForSession(session.sessionId)
                if (session.annotations.isNotEmpty()) {
                    cricketDao.upsertAnnotations(
                        session.annotations.map { ann ->
                            CricketAnnotationEntity(
                                annotationId = ann.id,
                                sessionId = session.sessionId,
                                timestampMs = ann.timestampMs,
                                type = ann.type,
                                label = ann.label,
                                colorHex = ann.colorHex,
                                notes = ann.notes
                            )
                        }
                    )
                }
            }
        }

    override fun observeBowlingSessions(matchId: String): Flow<List<BowlingAnalysisSession>> =
        cricketDao.observeAnalysisSessionsByDiscipline(matchId, DISCIPLINE_BOWLING)
            .map { entities -> entities.map { toBowlingSessionModel(it, cricketDao.getAnnotationsForSession(it.sessionId)) } }

    override suspend fun saveBowlingSession(session: BowlingAnalysisSession) =
        withContext(ioDispatcher) {
            runInTransaction {
                val now = System.currentTimeMillis()
                val existing = cricketDao.getAnalysisSessionById(session.sessionId)
                cricketDao.upsertAnalysisSession(
                    CricketAnalysisSessionEntity(
                        sessionId = session.sessionId,
                        matchId = session.matchId,
                        playerId = session.playerId.ifBlank { null },
                        discipline = DISCIPLINE_BOWLING,
                        primaryMediaUri = session.videoUriString,
                        comparisonMediaUri = session.comparisonVideoUriString,
                        classificationOrAction = session.actionType.name,
                        configJson = gson.toJson(session.technique),
                        manualObservationsJson = gson.toJson(session.smartObservations),
                        coachNotes = session.coachNotes,
                        createdAtMs = existing?.createdAtMs ?: now,
                        updatedAtMs = now
                    )
                )
                cricketDao.deleteAnnotationsForSession(session.sessionId)
                if (session.annotations.isNotEmpty()) {
                    cricketDao.upsertAnnotations(
                        session.annotations.map { ann ->
                            CricketAnnotationEntity(
                                annotationId = ann.id,
                                sessionId = session.sessionId,
                                timestampMs = ann.timestampMs,
                                type = ann.type,
                                label = ann.label,
                                colorHex = ann.colorHex,
                                notes = ann.notes
                            )
                        }
                    )
                }
            }
        }

    override fun observeAdvancedSessions(matchId: String): Flow<List<AdvancedCricketAnalysisSession>> =
        cricketDao.observeAnalysisSessionsByDiscipline(matchId, DISCIPLINE_ADVANCED)
            .map { entities -> entities.map { toAdvancedSessionModel(it, cricketDao.getAnnotationsForSession(it.sessionId)) } }

    override suspend fun saveAdvancedSession(
        session: AdvancedCricketAnalysisSession,
        primaryMediaUri: String,
        comparisonMediaUri: String
    ) = withContext(ioDispatcher) {
        runInTransaction {
            val now = System.currentTimeMillis()
            val existing = cricketDao.getAnalysisSessionById(session.sessionId)
            cricketDao.upsertAnalysisSession(
                CricketAnalysisSessionEntity(
                    sessionId = session.sessionId,
                    matchId = session.matchId,
                    playerId = session.playerId.ifBlank { null },
                    discipline = DISCIPLINE_ADVANCED,
                    sessionTitle = session.sessionTitle,
                    primaryMediaUri = primaryMediaUri,
                    comparisonMediaUri = comparisonMediaUri,
                    classificationOrAction = session.discipline,
                    calibrationJson = gson.toJson(session.calibration),
                    bookmarksJson = gson.toJson(session.bookmarks),
                    coachNotes = session.coachNotes,
                    createdAtMs = existing?.createdAtMs ?: now,
                    updatedAtMs = now
                )
            )
            cricketDao.deleteAnnotationsForSession(session.sessionId)
            if (session.annotations.isNotEmpty()) {
                cricketDao.upsertAnnotations(
                    session.annotations.map { ann ->
                        CricketAnnotationEntity(
                            annotationId = ann.id,
                            sessionId = session.sessionId,
                            timestampMs = ann.timestampMs,
                            type = ann.type,
                            label = ann.label,
                            colorHex = ann.colorHex,
                            strokeWidth = ann.strokeWidth,
                            notes = ann.notes
                        )
                    }
                )
            }
        }
    }

    override suspend fun deleteAnalysisSession(sessionId: String) = withContext(ioDispatcher) {
        cricketDao.deleteAnalysisSessionById(sessionId)
    }

    override fun observeTacticalSession(matchId: String): Flow<MatchTacticalSession?> =
        cricketDao.observeTacticalSessionForMatch(matchId).map { entity -> entity?.let(::toTacticalModel) }

    override suspend fun saveTacticalSession(session: MatchTacticalSession) =
        withContext(ioDispatcher) {
            cricketDao.upsertTacticalSession(
                CricketTacticalSessionEntity(
                    tacticalId = session.sessionId,
                    matchId = session.matchId,
                    fieldersJson = gson.toJson(session.fielders),
                    wagonWheelJson = gson.toJson(session.wagonWheelEntries),
                    pitchMapJson = gson.toJson(session.pitchMapEntries),
                    matchEventsJson = gson.toJson(session.matchEvents),
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }

    override suspend fun deleteTacticalSession(tacticalId: String) = withContext(ioDispatcher) {
        cricketDao.deleteTacticalSessionById(tacticalId)
    }

    override fun observeTrackingSession(matchId: String): Flow<SmartTrackingSession?> =
        cricketDao.observeTrackingSessionForMatch(matchId).map { entity -> entity?.let(::toTrackingModel) }

    override suspend fun saveTrackingSession(
        session: SmartTrackingSession,
        mediaUri: String,
        trackingMode: String
    ) = withContext(ioDispatcher) {
        cricketDao.upsertTrackingSession(
            CricketTrackingSessionEntity(
                trackingId = session.sessionId,
                matchId = session.matchId,
                mediaUri = mediaUri,
                trackingMode = trackingMode,
                playerTracksJson = gson.toJson(session.playerTracks),
                ballMarksJson = gson.toJson(session.ballTrajectory),
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    override suspend fun deleteTrackingSession(trackingId: String) = withContext(ioDispatcher) {
        cricketDao.deleteTrackingSessionById(trackingId)
    }

    override fun observeBroadcastProject(matchId: String): Flow<BroadcastProductionProject?> =
        cricketDao.observeBroadcastProjectForMatch(matchId).map { entity -> entity?.let(::toBroadcastModel) }

    override suspend fun saveBroadcastProject(project: BroadcastProductionProject, mediaUri: String) =
        withContext(ioDispatcher) {
            cricketDao.upsertBroadcastProject(
                CricketBroadcastProjectEntity(
                    broadcastId = project.projectId,
                    matchId = project.matchId,
                    projectTitle = project.projectTitle,
                    mediaUri = mediaUri,
                    scoreboardJson = gson.toJson(project.scoreboard),
                    graphicsJson = gson.toJson(project.graphicsLibrary),
                    commentaryJson = gson.toJson(project.commentaryLog),
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }

    override suspend fun deleteBroadcastProject(broadcastId: String) = withContext(ioDispatcher) {
        cricketDao.deleteBroadcastProjectById(broadcastId)
    }

    override fun observeExportRecords(): Flow<List<CricketExportRecordEntity>> =
        cricketDao.observeAllExportRecords()

    override suspend fun saveExportRecord(record: CricketExportRecordEntity) =
        withContext(ioDispatcher) { cricketDao.upsertExportRecord(record) }

    override suspend fun deleteExportRecord(exportId: String) =
        withContext(ioDispatcher) { cricketDao.deleteExportRecordById(exportId) }

    override suspend fun getTrackingMediaUri(matchId: String): String =
        withContext(ioDispatcher) {
            cricketDao.observeTrackingSessionForMatch(matchId).firstOrNull()?.mediaUri.orEmpty()
        }

    override suspend fun getAnalysisMediaUris(sessionId: String): Pair<String, String> =
        withContext(ioDispatcher) {
            val entity = cricketDao.getAnalysisSessionById(sessionId)
            (entity?.primaryMediaUri.orEmpty()) to (entity?.comparisonMediaUri.orEmpty())
        }

    override suspend fun getBroadcastMediaUri(matchId: String): String =
        withContext(ioDispatcher) {
            cricketDao.observeBroadcastProjectForMatch(matchId).firstOrNull()?.mediaUri.orEmpty()
        }

    override fun tryTakePersistableReadPermission(uri: Uri): Boolean {
        val ctx = context ?: return false
        return MediaUriManager.tryTakePersistableReadPermission(ctx, uri)
    }

    override suspend fun persistOrCopyMediaUri(uri: Uri, preferredSubdir: String): MediaPersistResult {
        val ctx = context ?: return MediaPersistResult(
            effectiveUri = uri,
            isPersisted = false,
            copiedToAppStorage = false,
            warningMessage = "No Android context available to persist media access."
        )
        return MediaUriManager.persistOrCopyMediaUri(ctx, uri, preferredSubdir)
    }

    override suspend fun validateMediaUri(uriString: String?): CricketMediaValidationState {
        val ctx = context ?: return if (uriString.isNullOrBlank()) {
            CricketMediaValidationState.Empty
        } else {
            CricketMediaValidationState.MissingOrUnreadable(
                uriString = uriString,
                status = MediaUriStatus.INVALID_URI,
                reason = "No Android context available to validate URI."
            )
        }
        val res = MediaUriManager.validateMediaUri(ctx, uriString)
        return when (res.status) {
            MediaUriStatus.EMPTY -> CricketMediaValidationState.Empty
            MediaUriStatus.ACCESSIBLE -> CricketMediaValidationState.Valid(res.uriString)
            else -> CricketMediaValidationState.MissingOrUnreadable(
                uriString = res.uriString,
                status = res.status,
                reason = res.message
            )
        }
    }

    private fun toMatchModel(e: CricketMatchEntity): CricketMatchProject = CricketMatchProject(
        matchId = e.matchId,
        matchTitle = e.matchTitle,
        teamHome = e.teamHome,
        teamAway = e.teamAway,
        matchDate = e.matchDate,
        format = runCatching { CricketMatchFormat.valueOf(e.formatName) }.getOrDefault(CricketMatchFormat.T20),
        venue = e.venue,
        matchType = runCatching { CricketMatchType.valueOf(e.matchTypeName) }.getOrDefault(CricketMatchType.OFFICIAL),
        videoSources = fromJsonList(e.videoSourcesJson, object : TypeToken<List<String>>() {}),
        playerIds = fromJsonList(e.playerIdsJson, object : TypeToken<List<String>>() {}),
        analysisNotes = e.analysisNotes,
        lastModifiedTimestamp = e.updatedAtMs
    )

    private fun toPlayerModel(e: CricketPlayerEntity): CricketPlayerProfile = CricketPlayerProfile(
        playerId = e.playerId,
        playerName = e.playerName,
        role = runCatching { PlayerRole.valueOf(e.roleName) }.getOrDefault(PlayerRole.BATSMAN),
        battingStyle = e.battingStyle,
        bowlingStyle = e.bowlingStyle,
        avatarUri = e.avatarUri,
        notes = e.notes
    )

    private fun toBattingSessionModel(
        e: CricketAnalysisSessionEntity,
        annotations: List<CricketAnnotationEntity>
    ): BattingAnalysisSession = BattingAnalysisSession(
        sessionId = e.sessionId,
        matchId = e.matchId,
        playerId = e.playerId.orEmpty(),
        videoUriString = e.primaryMediaUri,
        comparisonVideoUriString = e.comparisonMediaUri,
        classification = runCatching { ShotClassificationType.valueOf(e.classificationOrAction) }
            .getOrDefault(ShotClassificationType.DRIVE),
        technique = fromJsonObject(e.configJson, BattingTechniqueConfig::class.java) ?: BattingTechniqueConfig(),
        annotations = annotations.map {
            BattingAnnotationItem(
                id = it.annotationId,
                type = it.type,
                label = it.label,
                colorHex = it.colorHex,
                timestampMs = it.timestampMs,
                notes = it.notes
            )
        },
        smartObservations = fromJsonList(e.manualObservationsJson, object : TypeToken<List<String>>() {}),
        coachNotes = e.coachNotes
    )

    private fun toBowlingSessionModel(
        e: CricketAnalysisSessionEntity,
        annotations: List<CricketAnnotationEntity>
    ): BowlingAnalysisSession = BowlingAnalysisSession(
        sessionId = e.sessionId,
        matchId = e.matchId,
        playerId = e.playerId.orEmpty(),
        videoUriString = e.primaryMediaUri,
        comparisonVideoUriString = e.comparisonMediaUri,
        actionType = runCatching { BowlingActionType.valueOf(e.classificationOrAction) }
            .getOrDefault(BowlingActionType.FAST),
        technique = fromJsonObject(e.configJson, BowlingTechniqueConfig::class.java) ?: BowlingTechniqueConfig(),
        annotations = annotations.map {
            BowlingAnnotationItem(
                id = it.annotationId,
                type = it.type,
                label = it.label,
                colorHex = it.colorHex,
                timestampMs = it.timestampMs,
                notes = it.notes
            )
        },
        smartObservations = fromJsonList(e.manualObservationsJson, object : TypeToken<List<String>>() {}),
        coachNotes = e.coachNotes
    )

    private fun toAdvancedSessionModel(
        e: CricketAnalysisSessionEntity,
        annotations: List<CricketAnnotationEntity>
    ): AdvancedCricketAnalysisSession = AdvancedCricketAnalysisSession(
        sessionId = e.sessionId,
        matchId = e.matchId,
        playerId = e.playerId.orEmpty(),
        sessionTitle = e.sessionTitle,
        discipline = e.classificationOrAction.ifBlank { "Batting" },
        calibration = fromJsonObject(e.calibrationJson, CricketCalibrationConfig::class.java) ?: CricketCalibrationConfig(),
        annotations = annotations.map {
            AdvancedCricketAnnotation(
                id = it.annotationId,
                type = it.type,
                timestampMs = it.timestampMs,
                label = it.label,
                colorHex = it.colorHex,
                strokeWidth = it.strokeWidth,
                notes = it.notes
            )
        },
        bookmarks = fromJsonList(e.bookmarksJson, object : TypeToken<List<Long>>() {}),
        coachNotes = e.coachNotes,
        lastModifiedTimestamp = e.updatedAtMs
    )

    private fun toTacticalModel(e: CricketTacticalSessionEntity): MatchTacticalSession = MatchTacticalSession(
        sessionId = e.tacticalId,
        matchId = e.matchId,
        fielders = fromJsonList(e.fieldersJson, object : TypeToken<List<FieldPositionItem>>() {}),
        wagonWheelEntries = fromJsonList(e.wagonWheelJson, object : TypeToken<List<WagonWheelEntry>>() {}),
        pitchMapEntries = fromJsonList(e.pitchMapJson, object : TypeToken<List<PitchMapEntry>>() {}),
        matchEvents = fromJsonList(e.matchEventsJson, object : TypeToken<List<MatchEventEntry>>() {})
    )

    private fun toTrackingModel(e: CricketTrackingSessionEntity): SmartTrackingSession = SmartTrackingSession(
        sessionId = e.trackingId,
        matchId = e.matchId,
        playerTracks = fromJsonList(e.playerTracksJson, object : TypeToken<List<PlayerTrackPoint>>() {}),
        ballTrajectory = fromJsonList(e.ballMarksJson, object : TypeToken<List<BallTrackPoint>>() {}),
        isAutoDetectionEnabled = false
    )

    private fun toBroadcastModel(e: CricketBroadcastProjectEntity): BroadcastProductionProject = BroadcastProductionProject(
        projectId = e.broadcastId,
        matchId = e.matchId,
        projectTitle = e.projectTitle,
        scoreboard = fromJsonObject(e.scoreboardJson, BroadcastScoreboardModel::class.java) ?: BroadcastScoreboardModel(),
        graphicsLibrary = fromJsonList(e.graphicsJson, object : TypeToken<List<BroadcastGraphicItem>>() {}),
        commentaryLog = fromJsonList(e.commentaryJson, object : TypeToken<List<BroadcastCommentaryEntry>>() {}),
        lastModifiedTimestamp = e.updatedAtMs
    )

    private fun <T> fromJsonList(raw: String, typeToken: TypeToken<List<T>>): List<T> {
        if (raw.isBlank()) return emptyList()
        return runCatching { gson.fromJson<List<T>>(raw, typeToken.type) ?: emptyList() }
            .getOrDefault(emptyList())
    }

    private fun <T> fromJsonObject(raw: String, clazz: Class<T>): T? {
        if (raw.isBlank()) return null
        return runCatching { gson.fromJson(raw, clazz) }.getOrNull()
    }

    companion object {
        const val DISCIPLINE_BATTING = "BATTING"
        const val DISCIPLINE_BOWLING = "BOWLING"
        const val DISCIPLINE_ADVANCED = "ADVANCED"
    }
}
