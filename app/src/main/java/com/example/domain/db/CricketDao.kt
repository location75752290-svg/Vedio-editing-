package com.example.domain.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Room DAO for Cricket Pro (Stages 10.1–10.7) tables introduced in schema version 7.
 *
 * Kept separate from [AppDao] so all 16 pre-existing Room v6 DAOs remain untouched.
 */
@Dao
interface CricketDao {

    // -------------------------------------------------------------------------
    // Matches
    // -------------------------------------------------------------------------
    @Query("SELECT * FROM cricket_matches ORDER BY updatedAtMs DESC")
    fun observeAllMatches(): Flow<List<CricketMatchEntity>>

    @Query("SELECT * FROM cricket_matches WHERE matchId = :matchId LIMIT 1")
    suspend fun getMatchById(matchId: String): CricketMatchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatch(match: CricketMatchEntity)

    @Query("DELETE FROM cricket_matches WHERE matchId = :matchId")
    suspend fun deleteMatchById(matchId: String)

    // -------------------------------------------------------------------------
    // Players
    // -------------------------------------------------------------------------
    @Query("SELECT * FROM cricket_players ORDER BY updatedAtMs DESC")
    fun observeAllPlayers(): Flow<List<CricketPlayerEntity>>

    @Query("SELECT * FROM cricket_players WHERE matchId = :matchId ORDER BY playerName ASC")
    fun observePlayersForMatch(matchId: String): Flow<List<CricketPlayerEntity>>

    @Query("SELECT * FROM cricket_players WHERE playerId = :playerId LIMIT 1")
    suspend fun getPlayerById(playerId: String): CricketPlayerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlayer(player: CricketPlayerEntity)

    @Query("DELETE FROM cricket_players WHERE playerId = :playerId")
    suspend fun deletePlayerById(playerId: String)

    // -------------------------------------------------------------------------
    // Analysis Sessions (Batting, Bowling, Advanced)
    // -------------------------------------------------------------------------
    @Query("SELECT * FROM cricket_analysis_sessions WHERE matchId = :matchId ORDER BY updatedAtMs DESC")
    fun observeAnalysisSessionsForMatch(matchId: String): Flow<List<CricketAnalysisSessionEntity>>

    @Query("SELECT * FROM cricket_analysis_sessions WHERE matchId = :matchId AND discipline = :discipline ORDER BY updatedAtMs DESC")
    fun observeAnalysisSessionsByDiscipline(
        matchId: String,
        discipline: String
    ): Flow<List<CricketAnalysisSessionEntity>>

    @Query("SELECT * FROM cricket_analysis_sessions WHERE sessionId = :sessionId LIMIT 1")
    suspend fun getAnalysisSessionById(sessionId: String): CricketAnalysisSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnalysisSession(session: CricketAnalysisSessionEntity)

    @Query("DELETE FROM cricket_analysis_sessions WHERE sessionId = :sessionId")
    suspend fun deleteAnalysisSessionById(sessionId: String)

    // -------------------------------------------------------------------------
    // Annotations
    // -------------------------------------------------------------------------
    @Query("SELECT * FROM cricket_annotations WHERE sessionId = :sessionId ORDER BY timestampMs ASC")
    fun observeAnnotationsForSession(sessionId: String): Flow<List<CricketAnnotationEntity>>

    @Query("SELECT * FROM cricket_annotations WHERE sessionId = :sessionId ORDER BY timestampMs ASC")
    suspend fun getAnnotationsForSession(sessionId: String): List<CricketAnnotationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnnotation(annotation: CricketAnnotationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnnotations(annotations: List<CricketAnnotationEntity>)

    @Query("DELETE FROM cricket_annotations WHERE annotationId = :annotationId")
    suspend fun deleteAnnotationById(annotationId: String)

    @Query("DELETE FROM cricket_annotations WHERE sessionId = :sessionId")
    suspend fun deleteAnnotationsForSession(sessionId: String)

    // -------------------------------------------------------------------------
    // Tactical Sessions
    // -------------------------------------------------------------------------
    @Query("SELECT * FROM cricket_tactical_sessions WHERE matchId = :matchId ORDER BY updatedAtMs DESC LIMIT 1")
    fun observeTacticalSessionForMatch(matchId: String): Flow<CricketTacticalSessionEntity?>

    @Query("SELECT * FROM cricket_tactical_sessions WHERE tacticalId = :tacticalId LIMIT 1")
    suspend fun getTacticalSessionById(tacticalId: String): CricketTacticalSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTacticalSession(session: CricketTacticalSessionEntity)

    @Query("DELETE FROM cricket_tactical_sessions WHERE tacticalId = :tacticalId")
    suspend fun deleteTacticalSessionById(tacticalId: String)

    // -------------------------------------------------------------------------
    // Tracking Sessions
    // -------------------------------------------------------------------------
    @Query("SELECT * FROM cricket_tracking_sessions WHERE matchId = :matchId ORDER BY updatedAtMs DESC LIMIT 1")
    fun observeTrackingSessionForMatch(matchId: String): Flow<CricketTrackingSessionEntity?>

    @Query("SELECT * FROM cricket_tracking_sessions WHERE trackingId = :trackingId LIMIT 1")
    suspend fun getTrackingSessionById(trackingId: String): CricketTrackingSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackingSession(session: CricketTrackingSessionEntity)

    @Query("DELETE FROM cricket_tracking_sessions WHERE trackingId = :trackingId")
    suspend fun deleteTrackingSessionById(trackingId: String)

    // -------------------------------------------------------------------------
    // Broadcast Projects
    // -------------------------------------------------------------------------
    @Query("SELECT * FROM cricket_broadcast_projects WHERE matchId = :matchId ORDER BY updatedAtMs DESC LIMIT 1")
    fun observeBroadcastProjectForMatch(matchId: String): Flow<CricketBroadcastProjectEntity?>

    @Query("SELECT * FROM cricket_broadcast_projects WHERE broadcastId = :broadcastId LIMIT 1")
    suspend fun getBroadcastProjectById(broadcastId: String): CricketBroadcastProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBroadcastProject(project: CricketBroadcastProjectEntity)

    @Query("DELETE FROM cricket_broadcast_projects WHERE broadcastId = :broadcastId")
    suspend fun deleteBroadcastProjectById(broadcastId: String)

    // -------------------------------------------------------------------------
    // Export Records
    // -------------------------------------------------------------------------
    @Query("SELECT * FROM cricket_export_records ORDER BY createdAtMs DESC")
    fun observeAllExportRecords(): Flow<List<CricketExportRecordEntity>>

    @Query("SELECT * FROM cricket_export_records WHERE broadcastId = :broadcastId ORDER BY createdAtMs DESC")
    fun observeExportRecordsForBroadcast(broadcastId: String): Flow<List<CricketExportRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExportRecord(record: CricketExportRecordEntity)

    @Query("DELETE FROM cricket_export_records WHERE exportId = :exportId")
    suspend fun deleteExportRecordById(exportId: String)
}
