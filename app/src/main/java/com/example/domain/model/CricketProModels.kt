package com.example.domain.model

import com.google.gson.annotations.SerializedName
import java.util.UUID

enum class CricketMatchFormat(val displayName: String) {
    T10("T10"),
    T20("T20"),
    ODI("ODI"),
    TEST("Test"),
    CUSTOM("Custom")
}

enum class CricketMatchType(val displayName: String) {
    PRACTICE("Practice"),
    TRAINING("Training Session"),
    OFFICIAL("Official Match")
}

enum class PlayerRole(val displayName: String) {
    BATSMAN("Batsman"),
    BOWLER("Bowler"),
    ALL_ROUNDER("All-Rounder"),
    WICKET_KEEPER("Wicket-Keeper")
}

data class CricketPlayerProfile(
    @SerializedName("playerId") val playerId: String = "pl_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("playerName") val playerName: String,
    @SerializedName("role") val role: PlayerRole = PlayerRole.BATSMAN,
    @SerializedName("battingStyle") val battingStyle: String = "Right-hand Bat",
    @SerializedName("bowlingStyle") val bowlingStyle: String = "Right-arm Fast",
    @SerializedName("avatarUri") val avatarUri: String = "",
    @SerializedName("notes") val notes: String = ""
)

data class CricketMatchProject(
    @SerializedName("matchId") val matchId: String = "cmp_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("matchTitle") val matchTitle: String,
    @SerializedName("teamHome") val teamHome: String,
    @SerializedName("teamAway") val teamAway: String,
    @SerializedName("matchDate") val matchDate: String = "Today",
    @SerializedName("format") val format: CricketMatchFormat = CricketMatchFormat.T20,
    @SerializedName("venue") val venue: String = "Main Stadium",
    @SerializedName("matchType") val matchType: CricketMatchType = CricketMatchType.OFFICIAL,
    @SerializedName("videoSources") val videoSources: List<String> = emptyList(),
    @SerializedName("playerIds") val playerIds: List<String> = emptyList(),
    @SerializedName("analysisNotes") val analysisNotes: String = "",
    @SerializedName("lastModifiedTimestamp") val lastModifiedTimestamp: Long = System.currentTimeMillis()
)
