package com.example.domain.model

import com.google.gson.annotations.SerializedName
import java.util.UUID

data class CricketCalibrationConfig(
    @SerializedName("referenceLengthMeters") val referenceLengthMeters: Float = 20.12f, // e.g. pitch length 22 yards / 20.12m
    @SerializedName("referencePixels") val referencePixels: Float = 400f,
    @SerializedName("isCalibrated") val isCalibrated: Boolean = false
) {
    val pixelsPerMeter: Float get() = if (referencePixels > 0f) referencePixels / referenceLengthMeters.coerceAtLeast(0.1f) else 1.0f

    fun convertPixelsToMeters(pixels: Float): Float = pixels / pixelsPerMeter
}

data class AdvancedCricketAnnotation(
    @SerializedName("id") val id: String = "aca_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("type") val type: String = "Line", // "Line", "Arrow", "Circle", "Rectangle", "Angle", "Text"
    @SerializedName("timestampMs") val timestampMs: Long = 0L,
    @SerializedName("label") val label: String = "",
    @SerializedName("colorHex") val colorHex: String = "#00E5FF",
    @SerializedName("strokeWidth") val strokeWidth: Float = 4f,
    @SerializedName("notes") val notes: String = ""
)

data class AdvancedCricketAnalysisSession(
    @SerializedName("sessionId") val sessionId: String = "acss_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("matchId") val matchId: String,
    @SerializedName("playerId") val playerId: String,
    @SerializedName("sessionTitle") val sessionTitle: String = "Advanced Technique Review",
    @SerializedName("discipline") val discipline: String = "Batting", // "Batting", "Bowling", "Fielding"
    @SerializedName("calibration") val calibration: CricketCalibrationConfig = CricketCalibrationConfig(),
    @SerializedName("annotations") val annotations: List<AdvancedCricketAnnotation> = emptyList(),
    @SerializedName("bookmarks") val bookmarks: List<Long> = emptyList(),
    @SerializedName("coachNotes") val coachNotes: String = "",
    @SerializedName("lastModifiedTimestamp") val lastModifiedTimestamp: Long = System.currentTimeMillis()
)
