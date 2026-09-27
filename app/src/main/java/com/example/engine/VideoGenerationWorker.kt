package com.example.engine

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.domain.db.AppDatabase
import com.example.domain.db.VideoGenerationJobEntity
import com.example.domain.model.JobStatus
import com.example.domain.model.MediaSourceType
import com.example.domain.model.TextToVideoProject
import com.example.domain.model.VideoGenerationRequest
import com.google.gson.Gson
import kotlinx.coroutines.delay
import java.io.File
import java.io.IOException

/**
 * VideoGenerationWorker:
 * Production WorkManager background worker managing asynchronous AI video generation:
 * - Executes off the main thread with robust retry policies
 * - Polls provider status until completion or failure
 * - Streams and validates downloaded video assets with VideoAssetValidator
 * - Persists real-time progress into Room database
 * - Guarantees honest labeling (REAL_AI_VIDEO only upon successful verification)
 */
class VideoGenerationWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    private val database = AppDatabase.getDatabase(appContext)
    private val jobDao = database.videoGenerationJobDao()
    private val projectDao = database.textToVideoDao()
    private val gson = Gson()

    override suspend fun doWork(): Result {
        val jobId = inputData.getString(KEY_JOB_ID) ?: return Result.failure()
        val projectId = inputData.getString(KEY_PROJECT_ID) ?: ""
        val sceneId = inputData.getString(KEY_SCENE_ID) ?: ""
        val prompt = inputData.getString(KEY_PROMPT) ?: ""
        val style = inputData.getString(KEY_STYLE) ?: "Cinematic"
        val ratio = inputData.getString(KEY_RATIO) ?: "16:9"
        val duration = inputData.getFloat(KEY_DURATION, 4.0f)
        val camera = inputData.getString(KEY_CAMERA) ?: "Dolly In"

        Log.i(TAG, "Starting background video generation worker for Job: $jobId (Scene: $sceneId)")

        // 1. Initialize or update job in Room
        var jobEntity = jobDao.getJobById(jobId) ?: VideoGenerationJobEntity(
            jobId = jobId,
            provider = "Google Veo 2 / 3.1 Cloud API",
            sceneId = sceneId,
            projectId = projectId,
            sessionId = "session_${System.currentTimeMillis()}",
            status = JobStatus.SUBMITTED.name,
            progress = 0.05f
        )
        jobDao.insertOrUpdateJob(jobEntity)

        val provider = RealVideoGenerationProvider(applicationContext)

        // 2. Check provider configuration
        if (!provider.isConfigured()) {
            val errorMsg = "Video AI Provider Not Configured in Secrets."
            Log.w(TAG, errorMsg)
            jobEntity = jobEntity.copy(
                status = JobStatus.FAILED.name,
                errorCode = "PROVIDER_NOT_CONFIGURED",
                errorMessage = errorMsg
            )
            jobDao.insertOrUpdateJob(jobEntity)
            return Result.failure(workDataOf(KEY_ERROR to errorMsg))
        }

        try {
            // 3. Submit generation request if not already active
            jobDao.updateJobProgress(jobId, JobStatus.PROCESSING.name, 0.15f)

            val request = VideoGenerationRequest(
                prompt = prompt,
                style = style,
                aspectRatio = ratio,
                duration = duration,
                cameraMotion = camera
            )

            val submitRes = provider.submitGeneration(request)
            if (submitRes.isFailure) {
                val err = submitRes.exceptionOrNull()?.localizedMessage ?: "Submission failed"
                jobDao.insertOrUpdateJob(jobEntity.copy(
                    status = JobStatus.FAILED.name,
                    errorCode = "SUBMISSION_ERROR",
                    errorMessage = err
                ))
                return if (runAttemptCount < 3) Result.retry() else Result.failure(workDataOf(KEY_ERROR to err))
            }

            val remoteJobId = submitRes.getOrThrow()

            // 4. Status polling loop
            var status = provider.getGenerationStatus(remoteJobId)
            var pollCount = 0
            while (status.status != JobStatus.COMPLETED && status.status != JobStatus.FAILED && status.status != JobStatus.CANCELLED) {
                if (isStopped) {
                    provider.cancelGeneration(remoteJobId)
                    jobDao.updateJobProgress(jobId, JobStatus.CANCELLED.name, status.progress)
                    return Result.failure()
                }

                delay(1000)
                status = provider.getGenerationStatus(remoteJobId)
                pollCount++

                val progress = 0.15f + (status.progress * 0.70f)
                jobDao.updateJobProgress(jobId, JobStatus.PROCESSING.name, progress)
                setProgress(workDataOf(KEY_PROGRESS to progress))

                if (pollCount > 60) { // 60 seconds timeout safeguard
                    throw IOException("Generation timed out after 60 seconds")
                }
            }

            if (status.status == JobStatus.FAILED || status.status == JobStatus.CANCELLED) {
                val failMsg = status.errorMessage ?: "Video generation failed at provider"
                jobDao.insertOrUpdateJob(jobEntity.copy(
                    status = JobStatus.FAILED.name,
                    errorMessage = failMsg
                ))
                return Result.failure(workDataOf(KEY_ERROR to failMsg))
            }

            // 5. Download result
            jobDao.updateJobProgress(jobId, JobStatus.DOWNLOADING.name, 0.88f)
            val cacheFile = File(applicationContext.cacheDir, "veo_${jobId}.mp4")
            val downloadRes = provider.downloadResult(remoteJobId, cacheFile)

            if (downloadRes.isFailure) {
                val dlError = downloadRes.exceptionOrNull()?.localizedMessage ?: "Download failed"
                jobDao.insertOrUpdateJob(jobEntity.copy(
                    status = JobStatus.FAILED.name,
                    errorMessage = dlError
                ))
                return if (runAttemptCount < 2) Result.retry() else Result.failure(workDataOf(KEY_ERROR to dlError))
            }

            val downloadedFile = downloadRes.getOrThrow()

            // 6. Real Video Validation using VideoAssetValidator
            jobDao.updateJobProgress(jobId, JobStatus.VALIDATING.name, 0.95f)
            val validation = VideoAssetValidator.validateVideoFile(downloadedFile, autoDeleteIfCorrupt = true)

            if (!validation.isValid) {
                val validationError = "Validation failed: ${validation.errorMessage}"
                Log.e(TAG, validationError)
                jobDao.insertOrUpdateJob(jobEntity.copy(
                    status = JobStatus.FAILED.name,
                    errorCode = "CORRUPT_ASSET",
                    errorMessage = validationError
                ))
                return Result.failure(workDataOf(KEY_ERROR to validationError))
            }

            // Store validated file into TextToVideoAssetCache
            val assetCache = TextToVideoAssetCache(applicationContext)
            val cachedFile = assetCache.saveSceneVideo(projectId, sceneId, downloadedFile)
            val sceneAsset = SceneAsset(
                assetId = jobId,
                projectId = projectId,
                sessionId = jobEntity.sessionId,
                sceneId = sceneId,
                file = cachedFile,
                mediaSourceType = MediaSourceType.REAL_AI_VIDEO,
                provider = "Google Veo",
                engine = "veo-2.0-generate-001",
                durationSeconds = duration,
                isValid = true
            )
            assetCache.saveSceneAssetMetadata(sceneAsset)

            // 7. Success: Mark Job Completed & attach to Scene in Project
            jobEntity = jobEntity.copy(
                status = JobStatus.COMPLETED.name,
                progress = 1.0f,
                localAssetPath = cachedFile.absolutePath,
                errorMessage = null
            )
            jobDao.insertOrUpdateJob(jobEntity)

            // Update Room project entity scene with REAL_AI_VIDEO badge
            if (projectId.isNotBlank()) {
                val projectEntity = projectDao.getProjectById(projectId)
                if (projectEntity != null) {
                    try {
                        val project = gson.fromJson(projectEntity.projectJson, TextToVideoProject::class.java)
                        val updatedScenes = project.scenes.map { sc ->
                            if (sc.id == sceneId) {
                                sc.copy(
                                    isVisualReady = true,
                                    generatedMediaUri = cachedFile.absolutePath,
                                    mediaSourceType = MediaSourceType.REAL_AI_VIDEO,
                                    mediaLabel = "REAL AI VIDEO",
                                    providerInfo = "Google Veo (veo-2.0-generate-001)",
                                    isNativeVideo = true,
                                    generationError = null
                                )
                            } else sc
                        }
                        val updatedProject = project.copy(scenes = updatedScenes)
                        projectDao.insertProject(projectEntity.copy(
                            projectJson = gson.toJson(updatedProject),
                            lastModifiedMs = System.currentTimeMillis()
                        ))
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to update project JSON in database: ${e.localizedMessage}")
                    }
                }
            }

            Log.i(TAG, "Successfully generated, validated, and persisted REAL_AI_VIDEO for Job: $jobId")
            return Result.success(workDataOf(
                KEY_OUTPUT_URI to cachedFile.absolutePath,
                KEY_JOB_ID to jobId
            ))

        } catch (e: Exception) {
            Log.e(TAG, "Worker execution exception: ${e.localizedMessage}", e)
            jobDao.insertOrUpdateJob(jobEntity.copy(
                status = JobStatus.FAILED.name,
                errorMessage = e.localizedMessage ?: "Unexpected failure"
            ))
            return if (runAttemptCount < 2 && e is IOException) {
                Result.retry()
            } else {
                Result.failure(workDataOf(KEY_ERROR to (e.localizedMessage ?: "Unknown error")))
            }
        }
    }

    companion object {
        private const val TAG = "VideoGenerationWorker"
        const val KEY_JOB_ID = "key_job_id"
        const val KEY_PROJECT_ID = "key_project_id"
        const val KEY_SCENE_ID = "key_scene_id"
        const val KEY_PROMPT = "key_prompt"
        const val KEY_STYLE = "key_style"
        const val KEY_RATIO = "key_ratio"
        const val KEY_DURATION = "key_duration"
        const val KEY_CAMERA = "key_camera"
        const val KEY_PROGRESS = "key_progress"
        const val KEY_OUTPUT_URI = "key_output_uri"
        const val KEY_ERROR = "key_error"
    }
}
