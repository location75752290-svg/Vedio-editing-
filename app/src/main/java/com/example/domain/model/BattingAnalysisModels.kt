package com.example.domain.model

import com.google.gson.annotations.SerializedName
import java.util.UUID

enum class ShotClassificationType(val displayName: String) {
    DRIVE("Drive"),
    PULL("Pull"),
    HOOK("Hook"),
    CUT("Cut"),
    SWEEP("Sweep"),
    REVERSE_SWEEP("Reverse Sweep"),
    FLICK("Flick"),
    DEFENSIVE("Defensive Shot"),
    CUSTOM("Custom Shot")
}

data class BattingTechniqueConfig(
    @SerializedName("stanceNotes") val stanceNotes: String = "Balanced, head over front foot",
    @SerializedName("gripNotes") val gripNotes: String = "Top hand dominant, V aligned",
    @SerializedName("backliftNotes") val backliftNotes: String = "Straight back toward slips",
    @SerializedName("headPositionNotes") val headPositionNotes: String = "Level and tracking line of ball",
    @SerializedName("frontFootNotes") val frontFootNotes: String = "Full stride to pitch of delivery",
    @SerializedName("backFootNotes") val backFootNotes: String = "Pivoted and secure",
    @SerializedName("balanceNotes") val balanceNotes: String = "Center of gravity maintained",
    @SerializedName("contactPointNotes") val contactPointNotes: String = "Under eyes, close to pad",
    @SerializedName("followThroughNotes") val followThroughNotes: String = "Full extension down the ground",
    @SerializedName("shotDirection") val shotDirection: String = "Mid-Off / Extra Cover"
)

data class BattingAnnotationItem(
    @SerializedName("id") val id: String = "ban_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("type") val type: String = "Line", // "Line", "Arrow", "Circle", "Angle", "Text"
    @SerializedName("label") val label: String = "",
    @SerializedName("colorHex") val colorHex: String = "#00E5FF",
    @SerializedName("timestampMs") val timestampMs: Long = 0L,
    @SerializedName("notes") val notes: String = ""
)

data class BattingAnalysisSession(
    @SerializedName("sessionId") val sessionId: String = "bas_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("matchId") val matchId: String,
    @SerializedName("playerId") val playerId: String,
    @SerializedName("videoUriString") val videoUriString: String = "",
    @SerializedName("comparisonVideoUriString") val comparisonVideoUriString: String = "",
    @SerializedName("classification") val classification: ShotClassificationType = ShotClassificationType.DRIVE,
    @SerializedName("technique") val technique: BattingTechniqueConfig = BattingTechniqueConfig(),
    @SerializedName("annotations") val annotations: List<BattingAnnotationItem> = emptyList(),
    @SerializedName("smartObservations") val smartObservations: List<String> = emptyList(),
    @SerializedName("coachNotes") val coachNotes: String = ""
)
