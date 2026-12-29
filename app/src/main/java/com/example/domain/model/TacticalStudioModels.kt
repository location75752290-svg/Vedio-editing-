package com.example.domain.model

import com.google.gson.annotations.SerializedName
import java.util.UUID

data class FieldPositionItem(
    @SerializedName("id") val id: String = "fp_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("name") val name: String,
    @SerializedName("xNorm") val xNorm: Float, // 0f to 1f on pitch map
    @SerializedName("yNorm") val yNorm: Float
)

data class WagonWheelEntry(
    @SerializedName("id") val id: String = "ww_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("batterName") val batterName: String,
    @SerializedName("angleDegrees") val angleDegrees: Float,
    @SerializedName("runs") val runs: Int, // 0, 1, 2, 3, 4, 6
    @SerializedName("shotType") val shotType: String,
    @SerializedName("outcome") val outcome: String
)

data class PitchMapEntry(
    @SerializedName("id") val id: String = "pm_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("bowlerName") val bowlerName: String,
    @SerializedName("pitchX") val pitchX: Float,
    @SerializedName("pitchY") val pitchY: Float,
    @SerializedName("lineCategory") val lineCategory: String, // "Off Stump", "Wide", "Leg Side", "Middle"
    @SerializedName("lengthCategory") val lengthCategory: String, // "Full", "Good Length", "Short", "Yorker"
    @SerializedName("outcome") val outcome: String
)

data class MatchEventEntry(
    @SerializedName("id") val id: String = "me_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("overNumber") val overNumber: Int,
    @SerializedName("eventDescription") val eventDescription: String,
    @SerializedName("eventType") val eventType: String // "RUNS", "WICKET", "BOUNDARY", "EXTRA", "MOMENT"
)

data class MatchTacticalSession(
    @SerializedName("sessionId") val sessionId: String = "mts_${UUID.randomUUID().toString().take(8)}",
    @SerializedName("matchId") val matchId: String,
    @SerializedName("fielders") val fielders: List<FieldPositionItem> = defaultFielders(),
    @SerializedName("wagonWheelEntries") val wagonWheelEntries: List<WagonWheelEntry> = emptyList(),
    @SerializedName("pitchMapEntries") val pitchMapEntries: List<PitchMapEntry> = emptyList(),
    @SerializedName("matchEvents") val matchEvents: List<MatchEventEntry> = emptyList()
) {
    companion object {
        fun defaultFielders(): List<FieldPositionItem> = listOf(
            FieldPositionItem(name = "Wicket-Keeper", xNorm = 0.5f, yNorm = 0.85f),
            FieldPositionItem(name = "First Slip", xNorm = 0.58f, yNorm = 0.82f),
            FieldPositionItem(name = "Second Slip", xNorm = 0.64f, yNorm = 0.80f),
            FieldPositionItem(name = "Gully", xNorm = 0.72f, yNorm = 0.75f),
            FieldPositionItem(name = "Point", xNorm = 0.82f, yNorm = 0.55f),
            FieldPositionItem(name = "Cover", xNorm = 0.75f, yNorm = 0.35f),
            FieldPositionItem(name = "Mid-Off", xNorm = 0.58f, yNorm = 0.25f),
            FieldPositionItem(name = "Mid-On", xNorm = 0.42f, yNorm = 0.25f),
            FieldPositionItem(name = "Mid-Wicket", xNorm = 0.25f, yNorm = 0.35f),
            FieldPositionItem(name = "Square Leg", xNorm = 0.18f, yNorm = 0.55f),
            FieldPositionItem(name = "Fine Leg", xNorm = 0.35f, yNorm = 0.82f)
        )
    }
}
