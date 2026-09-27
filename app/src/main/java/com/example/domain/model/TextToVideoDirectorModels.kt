package com.example.domain.model

import java.util.UUID

/**
 * AIStoryPlan:
 * Output of the AI Story Director before storyboard generation.
 */
data class AIStoryPlan(
    val storyTitle: String,
    val hook: String,
    val logline: String,
    val storyStructure: String, // e.g. "3-Act Narrative Arc", "Hero's Journey", "Hook-Problem-Solution"
    val sceneCount: Int,
    val sceneDescriptions: List<String>,
    val characterList: List<TtvCharacter>,
    val locations: List<TtvLocation>,
    val visualStyle: VideoVisualStyle,
    val cameraPlan: List<String>,
    val narration: List<String>,
    val dialogue: List<String>,
    val musicMood: String,
    val sfxSuggestions: List<String>,
    val ending: String,
    val cta: String
)

/**
 * TtvLocation:
 * Reusable location profile for location consistency.
 */
data class TtvLocation(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: LocationType = LocationType.STUDIO,
    val visualDescription: String,
    val architecture: String = "Modern industrial minimalist",
    val lighting: String = "Warm ambient practical lamps with cool screen highlights",
    val colorPalette: String = "Slate gray, deep navy, amber accents",
    val props: List<String> = listOf("Curved monitor", "Mechanical keyboard", "Coffee mug", "Notepad"),
    val timeOfDay: String = "Late evening",
    val referenceImageUri: String = "",
    val isLocked: Boolean = true
)

enum class LocationType(val displayName: String) {
    BEDROOM("Bedroom Workspace"),
    OFFICE("Modern Tech Office"),
    STREET("Urban Street"),
    STADIUM("Arena / Stadium"),
    STUDIO("Creative Studio"),
    CLASSROOM("Lecture / Classroom"),
    CITY("City Skyline / Rooftop"),
    CUSTOM("Custom Environment")
}

/**
 * CharacterContinuityState:
 * Tracks scene-to-scene character state to prevent continuity drift.
 */
data class CharacterContinuityState(
    val sceneIndex: Int,
    val characterId: String,
    val characterName: String,
    val clothing: String,
    val location: String,
    val props: List<String> = emptyList(),
    val position: String = "Center framed, standing",
    val timeOfDay: String = "Day",
    val emotionalState: String = "Focused and determined",
    val injuriesOrChanges: String = "None",
    val objectsHeld: List<String> = emptyList()
)

/**
 * StyleLockConfig:
 * Locks visual aesthetics across all generated scenes.
 */
data class StyleLockConfig(
    val visualStyle: VideoVisualStyle = VideoVisualStyle.CINEMATIC,
    val colorPalette: String = "Kodak 2383 cinematic film print, rich teal and warm orange skin tones",
    val lensStyle: String = "35mm anamorphic with subtle horizontal streak flaring",
    val filmGrain: String = "Fine 35mm organic film grain, clean sensor simulation",
    val lighting: String = "3-point Hollywood lighting with volumetric atmospheric haze",
    val contrast: String = "Medium-high filmic dynamic contrast with soft roll-off highlights",
    val cameraLanguage: String = "Deliberate cinematic dolly and tracking moves, zero erratic jitter",
    val isLocked: Boolean = true
)

/**
 * CameraLensType:
 * Focal lengths for the Camera Director.
 */
enum class CameraLensType(val focalLength: String, val aesthetic: String) {
    LENS_24MM("24mm", "Expansive wide field of view, environmental scale and deep context"),
    LENS_35MM("35mm", "Natural human field of view, versatile cinematic documentary feel"),
    LENS_50MM("50mm", "True-to-life perspective, zero distortion, classic cinema standard"),
    LENS_85MM("85mm", "Cinematic portrait compression, creamy shallow depth of field, striking subject separation"),
    LENS_135MM("135mm", "Extreme background compression, intense dramatic intimacy")
}

enum class CameraMotionSpeed(val displayName: String, val speedModifier: String) {
    STATIC("Static Locked-Off", "locked-off tripod stability, zero movement"),
    SLOW("Slow Cinematic", "slow deliberate gentle drift, 0.5x subtle pace"),
    MEDIUM("Medium Natural", "natural fluid camera movement, organic pacing"),
    FAST("Fast Dynamic", "rapid energetic whip and kinetic punch")
}

/**
 * ContinuityWarning:
 * Emitted by SceneContinuityEngine when inconsistencies are detected.
 */
data class ContinuityWarning(
    val id: String = UUID.randomUUID().toString(),
    val sceneNumber: Int,
    val category: String, // Character, Location, Lighting, Props, Timing
    val severity: WarningSeverity = WarningSeverity.WARNING,
    val message: String,
    val suggestedFix: String
)

enum class WarningSeverity {
    INFO,
    WARNING,
    ERROR
}

/**
 * BRollSuggestion:
 * Emitted by AIBRollDirectorEngine.
 */
data class BRollSuggestion(
    val id: String = UUID.randomUUID().toString(),
    val sceneIndex: Int,
    val narrationTrigger: String,
    val title: String,
    val visualPrompt: String,
    val shotType: String = "Macro Insert",
    val durationSeconds: Float = 3.5f,
    val relevanceScore: Float = 0.92f,
    val suggestedSceneNumber: Int = sceneIndex + 1,
    val reason: String = "Supports narration context and visual pacing",
    val startPositionSeconds: Float = 1.0f,
    val endPositionSeconds: Float = 4.5f,
    val narrationAlignment: String = narrationTrigger
)

/**
 * QualityAuditItem:
 * Pre-export quality assurance check item.
 */
data class QualityAuditItem(
    val category: String,
    val status: QualityStatus,
    val title: String,
    val details: String,
    val fixActionDescription: String? = null
)

enum class QualityStatus {
    PASS,
    WARNING,
    ERROR
}

data class QualityAuditReport(
    val isReadyForExport: Boolean,
    val passCount: Int,
    val warningCount: Int,
    val errorCount: Int,
    val items: List<QualityAuditItem>
)

/**
 * VersionSnapshot:
 * Saved checkpoint of a TextToVideo project for Version History.
 */
data class VersionSnapshot(
    val id: String = UUID.randomUUID().toString(),
    val versionName: String, // "V1", "V2", "Pre-Regeneration Backup"
    val timestamp: Long = System.currentTimeMillis(),
    val notes: String = "Auto-saved snapshot",
    val sceneCount: Int,
    val projectJson: String
)

/**
 * GenerationCostEstimate:
 * Usage and cost transparency before generation.
 */
data class GenerationCostEstimate(
    val sceneCount: Int,
    val estimatedOperations: Int,
    val primaryProvider: String,
    val mediaTypeLabel: String,
    val apiCostDescription: String,
    val requiresExternalCredits: Boolean = false,
    val estimatedSecondsDuration: Int = 20
)
