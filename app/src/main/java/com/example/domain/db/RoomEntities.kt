package com.example.domain.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val durationSeconds: Float,
    val lastModifiedMs: Long = System.currentTimeMillis(),
    val thumbnailResId: Int = 0,
    val thumbnailUri: String = "",
    val isAutoSavedDraft: Boolean = false,
    val clipsDataJson: String = ""
)

@Entity(tableName = "export_history")
data class ExportHistoryEntity(
    @PrimaryKey val id: String,
    val timestampMs: Long,
    val title: String,
    val platformId: String,
    val resolution: String,
    val framerate: String,
    val durationSeconds: Float,
    val fileSizeMb: Float,
    val fileUri: String
)

@Entity(tableName = "media_items")
data class MediaItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val uri: String,
    val mediaType: String, // VIDEO, IMAGE, AUDIO
    val durationMs: Long,
    val sizeBytes: Long,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "text_to_video_projects")
data class TextToVideoProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val rawPrompt: String,
    val categoryName: String,
    val visualStyleName: String,
    val aspectRatioName: String,
    val statusName: String,
    val sceneCount: Int,
    val projectJson: String,
    val lastModifiedMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "video_generation_jobs")
data class VideoGenerationJobEntity(
    @PrimaryKey val jobId: String,
    val provider: String,
    val sceneId: String,
    val projectId: String,
    val sessionId: String,
    val submittedAt: Long = System.currentTimeMillis(),
    val status: String, // QUEUED, SUBMITTED, PROCESSING, DOWNLOADING, VALIDATING, COMPLETED, FAILED, CANCELLED
    val progress: Float = 0f,
    val remoteResultUrl: String? = null,
    val localAssetPath: String? = null,
    val errorCode: String? = null,
    val errorMessage: String? = null,
    val retryCount: Int = 0
)

@Entity(tableName = "project_snapshots")
data class ProjectSnapshotEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val title: String,
    val description: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val sceneCount: Int = 0,
    val stateJson: String
)

@Entity(tableName = "character_profiles")
data class CharacterProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val role: String,
    val description: String,
    val appearance: String,
    val clothing: String,
    val hair: String,
    val skinTone: String,
    val personality: String,
    val voiceProfileId: String,
    val ageRange: String,
    val referenceImageUri: String,
    val colorIdentity: String,
    val isLocked: Boolean = true,
    val updatedTimestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "director_projects")
data class DirectorProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val concept: String,
    val genre: String,
    val platformName: String,
    val visualStyleName: String,
    val durationSeconds: Int,
    val sceneCount: Int,
    val fullPlanJson: String,
    val lastModifiedMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "production_shots")
data class ProductionShotEntity(
    @PrimaryKey val shotId: String,
    val projectId: String,
    val sceneId: String,
    val sceneNumber: Int,
    val shotNumber: Int,
    val shotType: String,
    val cameraMovement: String,
    val lens: String,
    val aperture: String,
    val durationSeconds: Float,
    val visualPrompt: String,
    val negativePrompt: String,
    val characterIdsJson: String, // JSON list of string IDs
    val environmentProfileId: String,
    val styleProfileId: String,
    val audioCue: String,
    val beatMarkerMs: Long,
    val status: String,
    val takeCount: Int,
    val approvedTakeId: String?,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "production_takes")
data class ProductionTakeEntity(
    @PrimaryKey val takeId: String,
    val shotId: String,
    val takeLabel: String,
    val provider: String,
    val model: String,
    val mediaUri: String,
    val mediaSourceType: String, // REAL_AI_VIDEO, AI_IMAGE_MOTION, DEMO_SAMPLE
    val durationSeconds: Float,
    val resolution: String,
    val codec: String,
    val generationStatus: String,
    val validationStatus: String,
    val directorScore: Int,
    val reviewStatus: String,
    val reviewNotes: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "environment_profiles")
data class EnvironmentProfileEntity(
    @PrimaryKey val id: String,
    val sceneId: String,
    val locationName: String,
    val architecture: String,
    val weather: String,
    val timeOfDay: String,
    val lightingDirection: String,
    val colorPaletteHex: String,
    val backgroundElements: String,
    val atmosphere: String,
    val cameraLanguage: String
)

@Entity(tableName = "director_notes")
data class DirectorNoteEntity(
    @PrimaryKey val id: String,
    val targetType: String, // PROJECT, ACT, SCENE, SHOT, TAKE
    val targetId: String,
    val noteText: String,
    val includeInPrompt: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "final_cut_reviews")
data class FinalCutReviewEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val overallStatus: String, // PASS, WARNING, REVIEW_REQUIRED
    val overallScore: Int,
    val analysisMode: String, // METADATA_REVIEW, MEDIA_ANALYSIS, AI_VISUAL_REVIEW
    val totalIssues: Int,
    val issuesJson: String,
    val storyAuditSummary: String,
    val visualContinuitySummary: String,
    val pacingSummary: String,
    val audioMasterSummary: String,
    val dialogueSyncSummary: String,
    val platformComplianceSummary: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "final_cut_variants")
data class FinalCutVariantEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val variantType: String,
    val name: String,
    val description: String,
    val estimatedDurationSeconds: Float,
    val sourceSnapshotId: String = "",
    val shotOrderJson: String,
    val trimOperationsJson: String,
    val transitionOperationsJson: String,
    val audioOperationsJson: String,
    val captionOperationsJson: String,
    val platformTarget: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "final_cut_operations")
data class FinalCutOperationEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val operationType: String, // TRIM, REORDER, TRANSITION, AUDIO_DUCK, CAPTION_SYNC
    val targetTrack: String,
    val targetElementId: String,
    val payloadJson: String,
    val isApplied: Boolean = false,
    val appliedAt: Long = 0L
)

@Entity(tableName = "final_production_reports")
data class FinalProductionReportEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val projectName: String,
    val totalScenes: Int,
    val totalShots: Int,
    val approvedTakes: Int,
    val rejectedTakes: Int,
    val finalDurationSeconds: Float,
    val audioStatus: String,
    val captionStatus: String,
    val continuityStatus: String,
    val platformStatus: String,
    val qualityGateStatus: String, // READY_FOR_EXPORT, EXPORT_BLOCKED
    val warningsJson: String,
    val recommendationsJson: String,
    val snapshotId: String,
    val timestamp: Long = System.currentTimeMillis()
)




