package com.example.domain.model

import com.google.gson.annotations.SerializedName
import java.util.UUID

data class PlayerTrackPoint(
    @SerializedName("frameId") val frameId: String = "fr_${UUID.randomUUID().toString().take(6)}",
    @SerializedName("timestampMs") val timestampMs: Long,
    @SerializedName("playerId") val playerId: String,
    @SerializedName("playerName") val playerName: String,
    @SerializedName("leftNorm") val leftNorm: Float,
    @SerializedName("topNorm") val topNorm: Float,
    @SerializedName("rightNorm") val rightNorm: Float,
    @SerializedName("bottomNorm") val bottomNorm: Float,
    @SerializedName("isManualCorrection") val isManualCorrection: Boolean = false
)

data class BallTrackPoint(
    @SerializedName("frameId") val frameId: String = "frb_${UUID.randomUUID().toString().take(6)}",
    @SerializedName("timestampMs") val timestampMs: Long,
    @SerializedName("xNorm") val xNorm: Float,
    @SerializedName("yNorm") val yNorm: Float,
    @SerializedName("confidence") val confidence: Float = 0f,
    @SerializedName("isManualMarked") val isManualMarked: Boolean = false
)

data class SmartTrackingSession(
    @SerializedName("sessionId") val sessionId: String = "sts_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("matchId") val matchId: String,
    @SerializedName("playerTracks") val playerTracks: List<PlayerTrackPoint> = emptyList(),
    @SerializedName("ballTrajectory") val ballTrajectory: List<BallTrackPoint> = emptyList(),
    @SerializedName("isAutoDetectionEnabled") val isAutoDetectionEnabled: Boolean = false
)
