package com.example.domain.model

import com.google.gson.annotations.SerializedName
import java.util.UUID

enum class BowlingActionType(val displayName: String) {
    FAST("Fast / Seam"),
    MEDIUM("Medium Pace"),
    OFF_SPIN("Off Spin"),
    LEG_SPIN("Leg Spin"),
    LEFT_ORTHODOX("Left-arm Orthodox"),
    LEFT_WRIST("Left-arm Wrist Spin"),
    CUSTOM("Custom Action")
}

data class BowlingTechniqueConfig(
    @SerializedName("runUpNotes") val runUpNotes: String = "Controlled approach, balanced momentum",
    @SerializedName("gatherNotes") val gatherNotes: String = "Clean hands near chest",
    @SerializedName("deliveryStrideNotes") val deliveryStrideNotes: String = "Wide and stable base",
    @SerializedName("frontFootLandingNotes") val frontFootLandingNotes: String = "Firm landing pointing down pitch",
    @SerializedName("bowlingArmNotes") val bowlingArmNotes: String = "High arm action, minimal flexion",
    @SerializedName("releasePointNotes") val releasePointNotes: String = "Above head, maximum height",
    @SerializedName("followThroughNotes") val followThroughNotes: String = "Balanced completion across crease",
    @SerializedName("balanceNotes") val balanceNotes: String = "Solid posture and trunk rotation",
    @SerializedName("bodyAlignmentNotes") val bodyAlignmentNotes: String = "Shoulders parallel to target"
)

data class BowlingAnnotationItem(
    @SerializedName("id") val id: String = "bov_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("type") val type: String = "Vector", // "Vector", "ReleaseArc", "StrideLine", "Angle"
    @SerializedName("label") val label: String = "",
    @SerializedName("colorHex") val colorHex: String = "#FF4081",
    @SerializedName("timestampMs") val timestampMs: Long = 0L,
    @SerializedName("notes") val notes: String = ""
)

data class BowlingAnalysisSession(
    @SerializedName("sessionId") val sessionId: String = "bos_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("matchId") val matchId: String,
    @SerializedName("playerId") val playerId: String,
    @SerializedName("videoUriString") val videoUriString: String = "",
    @SerializedName("comparisonVideoUriString") val comparisonVideoUriString: String = "",
    @SerializedName("actionType") val actionType: BowlingActionType = BowlingActionType.FAST,
    @SerializedName("technique") val technique: BowlingTechniqueConfig = BowlingTechniqueConfig(),
    @SerializedName("annotations") val annotations: List<BowlingAnnotationItem> = emptyList(),
    @SerializedName("smartObservations") val smartObservations: List<String> = emptyList(),
    @SerializedName("coachNotes") val coachNotes: String = ""
)
