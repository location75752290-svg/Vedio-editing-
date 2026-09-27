package com.example.domain.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY lastModifiedMs DESC")
    fun getAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE isAutoSavedDraft = 1 LIMIT 1")
    suspend fun getAutoSavedDraft(): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)
}

@Dao
interface ExportHistoryDao {
    @Query("SELECT * FROM export_history ORDER BY timestampMs DESC")
    fun getExportHistory(): Flow<List<ExportHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExportRecord(record: ExportHistoryEntity)

    @Query("DELETE FROM export_history WHERE id = :id")
    suspend fun deleteExportRecord(id: String)
}

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_items ORDER BY addedAtMs DESC")
    fun getAllMediaItems(): Flow<List<MediaItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMediaItem(item: MediaItemEntity)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun deleteMediaItem(id: String)
}

@Dao
interface TextToVideoDao {
    @Query("SELECT * FROM text_to_video_projects ORDER BY lastModifiedMs DESC")
    fun getAllProjects(): Flow<List<TextToVideoProjectEntity>>

    @Query("SELECT * FROM text_to_video_projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): TextToVideoProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: TextToVideoProjectEntity)

    @Query("DELETE FROM text_to_video_projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)
}

@Dao
interface VideoGenerationJobDao {
    @Query("SELECT * FROM video_generation_jobs ORDER BY submittedAt DESC")
    fun getAllJobs(): Flow<List<VideoGenerationJobEntity>>

    @Query("SELECT * FROM video_generation_jobs WHERE projectId = :projectId ORDER BY submittedAt ASC")
    fun getJobsForProject(projectId: String): Flow<List<VideoGenerationJobEntity>>

    @Query("SELECT * FROM video_generation_jobs WHERE jobId = :jobId LIMIT 1")
    suspend fun getJobById(jobId: String): VideoGenerationJobEntity?

    @Query("SELECT * FROM video_generation_jobs WHERE sceneId = :sceneId ORDER BY submittedAt DESC LIMIT 1")
    suspend fun getJobBySceneId(sceneId: String): VideoGenerationJobEntity?

    @Query("SELECT * FROM video_generation_jobs WHERE status IN ('QUEUED', 'SUBMITTED', 'PROCESSING', 'DOWNLOADING', 'VALIDATING')")
    suspend fun getActiveJobs(): List<VideoGenerationJobEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateJob(job: VideoGenerationJobEntity)

    @Query("UPDATE video_generation_jobs SET status = :status, progress = :progress WHERE jobId = :jobId")
    suspend fun updateJobProgress(jobId: String, status: String, progress: Float)

    @Query("DELETE FROM video_generation_jobs WHERE jobId = :jobId")
    suspend fun deleteJobById(jobId: String)

    @Query("DELETE FROM video_generation_jobs WHERE projectId = :projectId")
    suspend fun deleteJobsForProject(projectId: String)
}

@Dao
interface ProjectSnapshotDao {
    @Query("SELECT * FROM project_snapshots WHERE projectId = :projectId ORDER BY timestampMs DESC")
    fun getSnapshotsForProject(projectId: String): Flow<List<ProjectSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: ProjectSnapshotEntity)

    @Query("DELETE FROM project_snapshots WHERE id = :id")
    suspend fun deleteSnapshotById(id: String)

    @Query("UPDATE project_snapshots SET title = :newTitle WHERE id = :id")
    suspend fun renameSnapshot(id: String, newTitle: String)
}

@Dao
interface CharacterProfileDao {
    @Query("SELECT * FROM character_profiles ORDER BY updatedTimestampMs DESC")
    fun getAllCharacters(): Flow<List<CharacterProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCharacter(character: CharacterProfileEntity)

    @Query("DELETE FROM character_profiles WHERE id = :id")
    suspend fun deleteCharacterById(id: String)
}

@Dao
interface DirectorProjectDao {
    @Query("SELECT * FROM director_projects ORDER BY lastModifiedMs DESC")
    fun getAllDirectorProjects(): Flow<List<DirectorProjectEntity>>

    @Query("SELECT * FROM director_projects WHERE id = :id LIMIT 1")
    suspend fun getDirectorProjectById(id: String): DirectorProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDirectorProject(project: DirectorProjectEntity)

    @Query("DELETE FROM director_projects WHERE id = :id")
    suspend fun deleteDirectorProject(id: String)
}

@Dao
interface ProductionShotDao {
    @Query("SELECT * FROM production_shots WHERE projectId = :projectId ORDER BY sceneNumber ASC, shotNumber ASC")
    fun getShotsForProject(projectId: String): Flow<List<ProductionShotEntity>>

    @Query("SELECT * FROM production_shots WHERE sceneId = :sceneId ORDER BY shotNumber ASC")
    fun getShotsForScene(sceneId: String): Flow<List<ProductionShotEntity>>

    @Query("SELECT * FROM production_shots WHERE shotId = :shotId LIMIT 1")
    suspend fun getShotById(shotId: String): ProductionShotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShots(shots: List<ProductionShotEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShot(shot: ProductionShotEntity)

    @Query("UPDATE production_shots SET status = :status, approvedTakeId = :approvedTakeId, updatedAt = :timestamp WHERE shotId = :shotId")
    suspend fun updateShotApproval(shotId: String, status: String, approvedTakeId: String?, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE production_shots SET status = :status, updatedAt = :timestamp WHERE shotId = :shotId")
    suspend fun updateShotStatus(shotId: String, status: String, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM production_shots WHERE projectId = :projectId")
    suspend fun deleteShotsForProject(projectId: String)
}

@Dao
interface ProductionTakeDao {
    @Query("SELECT * FROM production_takes WHERE shotId = :shotId ORDER BY createdAt ASC")
    fun getTakesForShot(shotId: String): Flow<List<ProductionTakeEntity>>

    @Query("SELECT * FROM production_takes WHERE takeId = :takeId LIMIT 1")
    suspend fun getTakeById(takeId: String): ProductionTakeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTake(take: ProductionTakeEntity)

    @Query("DELETE FROM production_takes WHERE takeId = :takeId")
    suspend fun deleteTakeById(takeId: String)

    @Query("DELETE FROM production_takes WHERE shotId = :shotId")
    suspend fun deleteTakesForShot(shotId: String)
}

@Dao
interface EnvironmentProfileDao {
    @Query("SELECT * FROM environment_profiles WHERE sceneId = :sceneId LIMIT 1")
    suspend fun getProfileForScene(sceneId: String): EnvironmentProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: EnvironmentProfileEntity)

    @Query("DELETE FROM environment_profiles WHERE sceneId = :sceneId")
    suspend fun deleteProfileForScene(sceneId: String)
}

@Dao
interface DirectorNoteDao {
    @Query("SELECT * FROM director_notes WHERE targetType = :targetType AND targetId = :targetId ORDER BY createdAt DESC")
    fun getNotesForTarget(targetType: String, targetId: String): Flow<List<DirectorNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: DirectorNoteEntity)

    @Query("DELETE FROM director_notes WHERE id = :id")
    suspend fun deleteNoteById(id: String)
}

@Dao
interface FinalCutReviewDao {
    @Query("SELECT * FROM final_cut_reviews WHERE projectId = :projectId ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestReviewForProject(projectId: String): FinalCutReviewEntity?

    @Query("SELECT * FROM final_cut_reviews WHERE projectId = :projectId ORDER BY timestamp DESC")
    fun getAllReviewsForProject(projectId: String): Flow<List<FinalCutReviewEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReview(review: FinalCutReviewEntity)

    @Query("DELETE FROM final_cut_reviews WHERE projectId = :projectId")
    suspend fun deleteReviewsForProject(projectId: String)
}

@Dao
interface FinalCutVariantDao {
    @Query("SELECT * FROM final_cut_variants WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun getVariantsForProject(projectId: String): Flow<List<FinalCutVariantEntity>>

    @Query("SELECT * FROM final_cut_variants WHERE id = :id LIMIT 1")
    suspend fun getVariantById(id: String): FinalCutVariantEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVariant(variant: FinalCutVariantEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVariants(variants: List<FinalCutVariantEntity>)

    @Query("DELETE FROM final_cut_variants WHERE id = :id")
    suspend fun deleteVariantById(id: String)
}

@Dao
interface FinalCutOperationDao {
    @Query("SELECT * FROM final_cut_operations WHERE projectId = :projectId ORDER BY appliedAt ASC")
    fun getOperationsForProject(projectId: String): Flow<List<FinalCutOperationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOperation(operation: FinalCutOperationEntity)

    @Query("UPDATE final_cut_operations SET isApplied = :isApplied, appliedAt = :timestamp WHERE id = :id")
    suspend fun updateOperationStatus(id: String, isApplied: Boolean, timestamp: Long)

    @Query("DELETE FROM final_cut_operations WHERE projectId = :projectId")
    suspend fun deleteOperationsForProject(projectId: String)
}

@Dao
interface FinalProductionReportDao {
    @Query("SELECT * FROM final_production_reports WHERE projectId = :projectId ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestReportForProject(projectId: String): FinalProductionReportEntity?

    @Query("SELECT * FROM final_production_reports ORDER BY timestamp DESC")
    fun getAllReports(): Flow<List<FinalProductionReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: FinalProductionReportEntity)

    @Query("DELETE FROM final_production_reports WHERE id = :id")
    suspend fun deleteReportById(id: String)
}




