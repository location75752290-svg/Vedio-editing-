package com.example.domain.model

import java.util.UUID

/**
 * Production Shot lifecycle statuses in AI Director Studio 7.0.
 */
enum class ProductionShotStatus(val displayName: String, val badgeColorHex: String) {
    PLANNED("Planned", "#9E9E9E"),
    READY("Ready", "#00E5FF"),
    QUEUED("Queued", "#FFB300"),
    GENERATING("Generating", "#9D4EDD"),
    DOWNLOADING("Downloading", "#29B6F6"),
    VALIDATING("Validating", "#7E57C2"),
    READY_FOR_REVIEW("Ready for Review", "#FF9100"),
    APPROVED("Approved", "#00E676"),
    RETAKE_REQUIRED("Retake Required", "#FF5252"),
    FAILED("Failed", "#FF1744"),
    SKIPPED("Skipped", "#757575"),
    ASSEMBLED("Assembled", "#00E5FF")
}

/**
 * Filter categories for the Production Board.
 */
enum class ProductionBoardFilter(val displayName: String) {
    ALL("All"),
    PLANNED("Planned"),
    GENERATING("Generating"),
    REVIEW("Review"),
    APPROVED("Approved"),
    FAILED("Failed"),
    RETAKE("Retake")
}

/**
 * Target scope for Director notes.
 */
enum class DirectorNoteTargetType {
    PROJECT,
    ACT,
    SCENE,
    SHOT,
    TAKE
}

/**
 * Failure reasons for targeted retakes.
 */
enum class RetakeReason(val title: String, val defaultGuidance: String) {
    CHARACTER_MISMATCH("Character Mismatch", "Preserve facial identity, costume lock, and hair texture exactly as specified in the Character Bible."),
    ENVIRONMENT_MISMATCH("Environment Mismatch", "Ensure scene architectural geometry, weather, and atmospheric depth match the Environment Profile."),
    LIGHTING_MISMATCH("Lighting Mismatch", "Correct lighting direction, color temperature, and contrast ratios to match the key light requirements."),
    CAMERA_MISMATCH("Camera Mismatch", "Maintain the specified lens focal length, camera height, and movement trajectory."),
    COMPOSITION_MISMATCH("Composition Mismatch", "Enforce framing rules (rule of thirds, center symmetry, golden ratio) and headroom/lead room."),
    MOTION_MISMATCH("Motion Mismatch", "Adjust subject motion speed, trajectory, and physics dynamics for realistic pacing."),
    PACING_MISMATCH("Pacing Mismatch", "Calibrate action timing to fit the scene duration and musical beat sync marker."),
    STYLE_MISMATCH("Style Mismatch", "Strictly adhere to the designated visual style token and color grading palette."),
    TECHNICAL_VALIDATION_FAILURE("Technical Validation Failure", "Correct bitrate, resolution mismatch, black frames, or container corruption.")
}

/**
 * Review evaluation review mode classification (honest AI vs metadata review).
 */
enum class ReviewEngineMode(val displayName: String) {
    METADATA_REVIEW("METADATA REVIEW"),
    AI_VISUAL_REVIEW("AI VISUAL REVIEW")
}

/**
 * Result status of the Director Review Engine.
 */
enum class ReviewStatus(val displayName: String) {
    PASS("PASS"),
    WARNING("WARNING"),
    RETAKE_REQUIRED("RETAKE REQUIRED")
}

/**
 * Individual criteria review result.
 */
data class CriterionReview(
    val name: String,
    val passed: Boolean,
    val details: String
)

/**
 * Comprehensive evaluation report from the AI Director Review Engine.
 */
data class DirectorReviewReport(
    val shotId: String,
    val takeId: String,
    val reviewMode: ReviewEngineMode,
    val status: ReviewStatus,
    val score: Int, // 0 - 100
    val summary: String,
    val criteria: List<CriterionReview>,
    val repairSuggestion: String? = null
)

/**
 * Individual production shot entity representation in domain logic.
 */
data class ProductionShot(
    val shotId: String = UUID.randomUUID().toString(),
    val projectId: String,
    val sceneId: String,
    val sceneNumber: Int = 1,
    val shotNumber: Int = 1,
    val shotType: CinematicShotType = CinematicShotType.MEDIUM,
    val cameraMovement: CameraDirectionType = CameraDirectionType.DOLLY_IN,
    val lens: String = "50mm f/1.8 Prime",
    val aperture: String = "f/2.8",
    val durationSeconds: Float = 3.5f,
    val visualPrompt: String,
    val negativePrompt: String = "blurry, low quality, distorted anatomy, cartoonish, artifacts, watermarks, text overlay",
    val characterIds: List<String> = emptyList(),
    val environmentProfileId: String = "",
    val styleProfileId: String = "",
    val audioCue: String = "",
    val beatMarkerMs: Long = 0L,
    val status: ProductionShotStatus = ProductionShotStatus.PLANNED,
    val takeCount: Int = 0,
    val approvedTakeId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Multi-take execution entity storing concrete rendered attempts.
 */
data class ProductionTake(
    val takeId: String = UUID.randomUUID().toString(),
    val shotId: String,
    val takeLabel: String = "Take A", // Take A, Take B, Take C...
    val provider: String = "VisionCut 2.5D Motion Engine",
    val model: String = "motion-v2.5-cinema",
    val mediaUri: String = "",
    val mediaSourceType: String = "AI_IMAGE_MOTION", // REAL_AI_VIDEO, AI_IMAGE_MOTION, DEMO_SAMPLE
    val durationSeconds: Float = 3.5f,
    val resolution: String = "1080x1920",
    val codec: String = "H.264 / AAC",
    val generationStatus: String = "COMPLETED",
    val validationStatus: String = "VALIDATED",
    val directorScore: Int = 92,
    val reviewStatus: ReviewStatus = ReviewStatus.PASS,
    val reviewNotes: String = "Frame composition matches rule-of-thirds, motion vectors clean.",
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Environment profile tracking architectural & weather continuity.
 */
data class EnvironmentContinuityProfile(
    val id: String = UUID.randomUUID().toString(),
    val sceneId: String,
    val locationName: String = "Neo Cyber City Streets",
    val architecture: String = "Futuristic neon architecture with wet reflective asphalt",
    val weather: String = "Light rain with street puddle reflections",
    val timeOfDay: String = "Night (2:00 AM)",
    val lightingDirection: String = "High-contrast rim lighting with cyan and magenta neon signs",
    val colorPaletteHex: String = "#00E5FF, #9D4EDD, #0D0E15",
    val backgroundElements: String = "Holographic billboards, distant flying vehicles, steam from manholes",
    val atmosphere: String = "Cinematic cyberpunk mystery and electric energy",
    val cameraLanguage: String = "Anamorphic widescreen bokeh, gentle steady glide"
)

/**
 * Reference package for character continuity lock.
 */
data class CharacterReferencePackage(
    val characterId: String,
    val characterName: String,
    val referenceImageUri: String,
    val appearanceLock: String,
    val wardrobeLock: String,
    val hairLock: String,
    val distinctiveFeatures: String,
    val voiceProfile: String,
    val isReferenceSupported: Boolean,
    val supportMessage: String
)

/**
 * Director annotation attached to project elements.
 */
data class DirectorNote(
    val id: String = UUID.randomUUID().toString(),
    val targetType: DirectorNoteTargetType,
    val targetId: String,
    val noteText: String,
    val includeInPrompt: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Comprehensive production progress indicators calculated from real state.
 */
data class ProductionProgressModel(
    val scenesPlanned: Int = 0,
    val scenesGenerated: Int = 0,
    val shotsPlanned: Int = 0,
    val shotsGenerated: Int = 0,
    val shotsApproved: Int = 0,
    val shotsRequiringRetake: Int = 0,
    val failedShots: Int = 0,
    val timelineAssembledPercent: Int = 0,
    val isAudioComplete: Boolean = false,
    val isQualityAuditPassed: Boolean = false,
    val overallPercentage: Int = 0
)

/**
 * Continuity discrepancy detected between adjacent shots.
 */
data class ContinuityIssue(
    val shotAId: String,
    val shotBId: String,
    val sceneNumber: Int,
    val issueType: String,
    val severity: ContinuitySeverity,
    val description: String,
    val repairSuggestion: String
)

enum class ContinuitySeverity(val displayName: String, val colorHex: String) {
    INFO("Info", "#00E5FF"),
    WARNING("Warning", "#FFB300"),
    CRITICAL("Critical", "#FF5252")
}
