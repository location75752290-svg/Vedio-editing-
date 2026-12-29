package com.example.domain.model

import com.google.gson.annotations.SerializedName
import java.util.UUID

enum class MatchFormatType(val displayName: String) {
    T20("T20 International"),
    ODI("One Day International"),
    TEST("Test Match")
}

data class BroadcastScoreboardModel(
    @SerializedName("teamHome") val teamHome: String = "",
    @SerializedName("teamAway") val teamAway: String = "",
    @SerializedName("battingTeam") val battingTeam: String = "",
    @SerializedName("runs") val runs: Int = 0,
    @SerializedName("wickets") val wickets: Int = 0,
    @SerializedName("overs") val overs: Int = 0,
    @SerializedName("ballsInCurrentOver") val ballsInCurrentOver: Int = 0,
    @SerializedName("targetScore") val targetScore: Int = 0,
    @SerializedName("format") val format: MatchFormatType = MatchFormatType.T20,
    @SerializedName("innings") val innings: Int = 1,
    @SerializedName("batsman1") val batsman1: String = "",
    @SerializedName("batsman2") val batsman2: String = "",
    @SerializedName("currentBowler") val currentBowler: String = "",
    @SerializedName("partnershipRuns") val partnershipRuns: Int = 0,
    @SerializedName("partnershipBalls") val partnershipBalls: Int = 0
) {
    val totalLegalBalls: Int get() = (overs * 6) + ballsInCurrentOver
    val currentRunRate: Float get() {
        val totalBallsBowled = totalLegalBalls
        if (totalBallsBowled <= 0) return 0f
        return (runs.toFloat() / totalBallsBowled.toFloat()) * 6f
    }
    val requiredRunRate: Float get() {
        val remainingRuns = (targetScore - runs).coerceAtLeast(0)
        val maxBalls = when (format) {
            MatchFormatType.T20 -> 120
            MatchFormatType.ODI -> 300
            MatchFormatType.TEST -> 540
        }
        val remainingBalls = (maxBalls - totalLegalBalls).coerceAtLeast(1)
        return (remainingRuns.toFloat() / remainingBalls.toFloat()) * 6f
    }
    val formattedOvers: String get() = "$overs.$ballsInCurrentOver"
}

data class BroadcastGraphicItem(
    @SerializedName("id") val id: String = "bg_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("title") val title: String,
    @SerializedName("type") val type: String = "Lower-Third", // "Opening Title", "Lower-Third", "Player Profile", "Match Summary"
    @SerializedName("subtitle") val subtitle: String = "",
    @SerializedName("durationSeconds") val durationSeconds: Int = 5,
    @SerializedName("animationType") val animationType: String = "Slide In" // "Fade In", "Slide In", "Scale", "Bounce"
)

data class BroadcastCommentaryEntry(
    @SerializedName("id") val id: String = "bce_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("timestampMs") val timestampMs: Long = 0L,
    @SerializedName("overNumber") val overNumber: String = "0.0",
    @SerializedName("commentaryText") val commentaryText: String,
    @SerializedName("eventType") val eventType: String = "NORMAL" // "NORMAL", "BOUNDARY", "WICKET", "SIX"
)

data class BroadcastProductionProject(
    @SerializedName("projectId") val projectId: String = "bpp_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("matchId") val matchId: String,
    @SerializedName("projectTitle") val projectTitle: String = "",
    @SerializedName("scoreboard") val scoreboard: BroadcastScoreboardModel = BroadcastScoreboardModel(),
    @SerializedName("graphicsLibrary") val graphicsLibrary: List<BroadcastGraphicItem> = emptyList(),
    @SerializedName("commentaryLog") val commentaryLog: List<BroadcastCommentaryEntry> = emptyList(),
    @SerializedName("lastModifiedTimestamp") val lastModifiedTimestamp: Long = System.currentTimeMillis()
) {
    companion object {
        fun defaultGraphics(): List<BroadcastGraphicItem> = emptyList()
    }
}
