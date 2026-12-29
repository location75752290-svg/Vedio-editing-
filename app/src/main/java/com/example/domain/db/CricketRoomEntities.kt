package com.example.domain.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Additive Room v7 entities for Cricket Pro (Stages 10.1–10.7).
 *
 * Kept in a dedicated file so all 16 pre-existing Room v6 entities in [RoomEntities]
 * remain completely untouched.
 */

@Entity(tableName = "cricket_matches")
data class CricketMatchEntity(
    @PrimaryKey val matchId: String,
    val matchTitle: String,
    val teamHome: String,
    val teamAway: String,
    val matchDate: String,
    val formatName: String,
    val venue: String,
    val matchTypeName: String,
    val primaryMediaUri: String = "",
    val videoSourcesJson: String = "[]",
    val playerIdsJson: String = "[]",
    val analysisNotes: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cricket_players",
    foreignKeys = [
        ForeignKey(
            entity = CricketMatchEntity::class,
            parentColumns = ["matchId"],
            childColumns = ["matchId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["matchId"])]
)
data class CricketPlayerEntity(
    @PrimaryKey val playerId: String,
    val matchId: String? = null,
    val playerName: String,
    val roleName: String,
    val battingStyle: String = "",
    val bowlingStyle: String = "",
    val avatarUri: String = "",
    val notes: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cricket_analysis_sessions",
    foreignKeys = [
        ForeignKey(
            entity = CricketMatchEntity::class,
            parentColumns = ["matchId"],
            childColumns = ["matchId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CricketPlayerEntity::class,
            parentColumns = ["playerId"],
            childColumns = ["playerId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["matchId"]), Index(value = ["playerId"])]
)
data class CricketAnalysisSessionEntity(
    @PrimaryKey val sessionId: String,
    val matchId: String,
    val playerId: String? = null,
    val discipline: String,
    val sessionTitle: String = "",
    val primaryMediaUri: String = "",
    val comparisonMediaUri: String = "",
    val classificationOrAction: String = "",
    val configJson: String = "{}",
    val calibrationJson: String = "{}",
    val manualObservationsJson: String = "[]",
    val bookmarksJson: String = "[]",
    val coachNotes: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cricket_annotations",
    foreignKeys = [
        ForeignKey(
            entity = CricketAnalysisSessionEntity::class,
            parentColumns = ["sessionId"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"])]
)
data class CricketAnnotationEntity(
    @PrimaryKey val annotationId: String,
    val sessionId: String,
    val timestampMs: Long = 0L,
    val type: String,
    val label: String = "",
    val colorHex: String = "#00E5FF",
    val strokeWidth: Float = 4f,
    val geometryJson: String = "{}",
    val notes: String = ""
)

@Entity(
    tableName = "cricket_tactical_sessions",
    foreignKeys = [
        ForeignKey(
            entity = CricketMatchEntity::class,
            parentColumns = ["matchId"],
            childColumns = ["matchId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["matchId"])]
)
data class CricketTacticalSessionEntity(
    @PrimaryKey val tacticalId: String,
    val matchId: String,
    val fieldersJson: String = "[]",
    val wagonWheelJson: String = "[]",
    val pitchMapJson: String = "[]",
    val matchEventsJson: String = "[]",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cricket_tracking_sessions",
    foreignKeys = [
        ForeignKey(
            entity = CricketMatchEntity::class,
            parentColumns = ["matchId"],
            childColumns = ["matchId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["matchId"])]
)
data class CricketTrackingSessionEntity(
    @PrimaryKey val trackingId: String,
    val matchId: String,
    val mediaUri: String = "",
    val trackingMode: String = "MANUAL",
    val playerTracksJson: String = "[]",
    val ballMarksJson: String = "[]",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cricket_broadcast_projects",
    foreignKeys = [
        ForeignKey(
            entity = CricketMatchEntity::class,
            parentColumns = ["matchId"],
            childColumns = ["matchId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["matchId"])]
)
data class CricketBroadcastProjectEntity(
    @PrimaryKey val broadcastId: String,
    val matchId: String,
    val projectTitle: String = "",
    val mediaUri: String = "",
    val scoreboardJson: String = "{}",
    val graphicsJson: String = "[]",
    val commentaryJson: String = "[]",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cricket_export_records",
    foreignKeys = [
        ForeignKey(
            entity = CricketBroadcastProjectEntity::class,
            parentColumns = ["broadcastId"],
            childColumns = ["broadcastId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["broadcastId"])]
)
data class CricketExportRecordEntity(
    @PrimaryKey val exportId: String,
    val broadcastId: String? = null,
    val outputUri: String,
    val durationMs: Long = 0L,
    val resolution: String = "",
    val validated: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)
