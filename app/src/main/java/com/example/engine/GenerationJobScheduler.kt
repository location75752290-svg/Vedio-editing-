package com.example.engine

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.domain.db.AppDatabase
import com.example.domain.db.VideoGenerationJobEntity
import com.example.domain.model.JobStatus
import com.example.domain.model.MediaSourceType
import com.example.domain.model.TextToVideoScene
import com.example.domain.model.VideoGenerationRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

interface WorkManagerClient {
    fun enqueueUniqueWork(
        uniqueWorkName: String,
        existingWorkPolicy: ExistingWorkPolicy,
        workRequest: OneTimeWorkRequest
    )

    fun cancelUniqueWork(uniqueWorkName: String)
    fun cancelAllWorkByTag(tag: String)
    fun getWorkInfoStateForUniqueWork(uniqueWorkName: String): WorkInfo.State?
}

class AndroidWorkManagerClient(context: Context) : WorkManagerClient {
    private val workManager: WorkManager by lazy { WorkManager.getInstance(context.applicationContext) }

    override fun enqueueUniqueWork(
        uniqueWorkName: String,
        existingWorkPolicy: ExistingWorkPolicy,
        workRequest: OneTimeWorkRequest
    ) {
        workManager.enqueueUniqueWork(uniqueWorkName, existingWorkPolicy, workRequest)
    }

    override fun cancelUniqueWork(uniqueWorkName: String) {
        workManager.cancelUniqueWork(uniqueWorkName)
    }

    override fun cancelAllWorkByTag(tag: String) {
        workManager.cancelAllWorkByTag(tag)
    }

    override fun getWorkInfoStateForUniqueWork(uniqueWorkName: String): WorkInfo.State? {
        return try {
            workManager.getWorkInfosForUniqueWork(uniqueWorkName).get()
                .firstOrNull()?.state
        } catch (e: Exception) {
            Log.w("GenWorkManagerClient", "Failed reading WorkInfo for '$uniqueWorkName': ${e.message}")
            null
        }
    }
}

data class JobReconciliationReport(
    val inspectedActiveJobs: Int = 0,
    val keptRunningJobs: Int = 0,
    val reconciledCompletedJobs: Int = 0,
    val reEnqueuedJobs: Int = 0,
    val markedCancelledJobs: Int = 0,
    val markedFailedJobs: Int = 0,
    val unknownSubmissionJobs: Int = 0,
    val orphansCleaned: Int = 0
)

/**
 * Coordinates reliable background AI video generation scheduling, retry, cancellation,
 * orphan metadata cleanup, and startup reconciliation strictly within Room v6 schema.
 */
class GenerationJobScheduler(
    private val context: Context,
    private val database: AppDatabase = AppDatabase.getDatabase(context),
    private val metadataStore: GenerationJobMetadataStore = GenerationJobMetadataStore(context),
    private val workManagerClient: WorkManagerClient = AndroidWorkManagerClient(context),
    private val assetCache: TextToVideoAssetCache = TextToVideoAssetCache(context),
    private val assetValidator: (File) -> VideoAssetValidator.ValidationResult = { file ->
        VideoAssetValidator.validateVideoFile(file, autoDeleteIfCorrupt = false)
    }
) {
    private val jobDao = database.videoGenerationJobDao()

    fun buildWorkRequest(
        jobId: String,
        projectId: String,
        sceneId: String,
        request: VideoGenerationRequest
    ): OneTimeWorkRequest {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        return OneTimeWorkRequestBuilder<VideoGenerationWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                INITIAL_BACKOFF_SECONDS,
                TimeUnit.SECONDS
            )
            .addTag(TAG_ALL_GENERATION_JOBS)
            .addTag(jobTag(jobId))
            .apply {
                if (projectId.isNotBlank()) {
                    addTag(projectTag(projectId))
                }
            }
            .setInputData(
                workDataOf(
                    VideoGenerationWorker.KEY_JOB_ID to jobId,
                    VideoGenerationWorker.KEY_PROJECT_ID to projectId,
                    VideoGenerationWorker.KEY_SCENE_ID to sceneId,
                    VideoGenerationWorker.KEY_PROMPT to request.prompt,
                    VideoGenerationWorker.KEY_STYLE to request.style,
                    VideoGenerationWorker.KEY_RATIO to request.aspectRatio,
                    VideoGenerationWorker.KEY_DURATION to request.duration,
                    VideoGenerationWorker.KEY_CAMERA to request.cameraMotion
                )
            )
            .build()
    }

    /**
     * Persists a `QUEUED` job row + atomic request metadata sidecar BEFORE enqueueing WorkManager.
     * Deduplicates active jobs for the same `(projectId, sceneId)`.
     */
    suspend fun enqueueSceneGeneration(
        projectId: String,
        scene: TextToVideoScene,
        style: String,
        aspectRatio: String,
        providerName: String = DEFAULT_PROVIDER_NAME
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanProjectId = projectId.trim()
        val cleanSceneId = scene.id.trim()
        val cleanPrompt = scene.visualDescription.trim()

        if (cleanSceneId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Scene ID cannot be blank."))
        }
        if (cleanPrompt.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Scene prompt cannot be blank."))
        }

        // Prevent duplicate scheduling for the same active (projectId, sceneId)
        val existingActive = jobDao.getActiveJobForProjectScene(cleanProjectId, cleanSceneId)
        if (existingActive != null) {
            val workState = workManagerClient.getWorkInfoStateForUniqueWork(uniqueWorkName(existingActive.jobId))
            if (workState == WorkInfo.State.ENQUEUED ||
                workState == WorkInfo.State.RUNNING ||
                workState == WorkInfo.State.BLOCKED
            ) {
                Log.i(TAG, "Reusing already active generation job '${existingActive.jobId}' for scene '$cleanSceneId'")
                return@withContext Result.success(existingActive.jobId)
            }
        }

        val jobId = "job_bg_${UUID.randomUUID().toString().take(10)}"
        val idempotencyKey = UUID.randomUUID().toString()
        val sessionId = "session_${System.currentTimeMillis()}"
        val request = VideoGenerationRequest(
            prompt = cleanPrompt,
            duration = scene.durationSeconds,
            aspectRatio = aspectRatio.ifBlank { "16:9" },
            cameraMotion = scene.cameraDirection.displayName,
            style = style.ifBlank { "Cinematic" }
        )

        val metadata = VideoGenerationJobMetadata(
            jobId = jobId,
            projectId = cleanProjectId,
            sceneId = cleanSceneId,
            provider = providerName,
            request = request,
            idempotencyKey = idempotencyKey,
            submissionPhase = GenerationSubmissionPhase.NOT_SUBMITTED
        )

        // Step 1: Atomically persist sidecar metadata first
        val metaSave = metadataStore.save(metadata)
        if (metaSave.isFailure) {
            return@withContext Result.failure(
                metaSave.exceptionOrNull() ?: IllegalStateException("Failed to persist job metadata.")
            )
        }

        // Step 2: Persist Room row as QUEUED before enqueueing WorkManager
        val jobEntity = VideoGenerationJobEntity(
            jobId = jobId,
            provider = providerName,
            sceneId = cleanSceneId,
            projectId = cleanProjectId,
            sessionId = sessionId,
            submittedAt = System.currentTimeMillis(),
            status = JobStatus.QUEUED.name,
            progress = 0f,
            remoteResultUrl = null,
            localAssetPath = null,
            errorCode = null,
            errorMessage = null,
            retryCount = 0
        )
        try {
            database.withTransaction {
                jobDao.insertOrUpdateJob(jobEntity)
            }
        } catch (e: Exception) {
            // Roll back sidecar so partial Room write leaves zero orphan metadata
            metadataStore.delete(jobId)
            return@withContext Result.failure(e)
        }

        // Step 3: Enqueue unique work AFTER durable persistence
        return@withContext try {
            val workRequest = buildWorkRequest(jobId, cleanProjectId, cleanSceneId, request)
            workManagerClient.enqueueUniqueWork(
                uniqueWorkName = uniqueWorkName(jobId),
                existingWorkPolicy = ExistingWorkPolicy.KEEP,
                workRequest = workRequest
            )
            Result.success(jobId)
        } catch (e: Exception) {
            val msg = "Failed to schedule background generation: ${e.message ?: "WorkManager error"}"
            Log.e(TAG, msg, e)
            runCatching {
                jobDao.updateJobStatusAndError(
                    jobId = jobId,
                    status = JobStatus.FAILED.name,
                    progress = 0f,
                    errorCode = "ENQUEUE_FAILED",
                    errorMessage = msg,
                    retryCount = 0
                )
            }
            metadataStore.save(
                metadata.copy(
                    submissionPhase = GenerationSubmissionPhase.FAILED_TRANSIENT,
                    isRetryableFailure = true,
                    lastErrorCode = "ENQUEUE_FAILED",
                    lastErrorMessage = msg
                )
            )
            Result.failure(e)
        }
    }

    /**
     * Explicitly retries a FAILED or CANCELLED job by verifying persisted request metadata,
     * preserving any already-accepted remote operation handle (to avoid duplicate remote submissions),
     * resetting status to QUEUED, incrementing retryCount, and re-enqueueing WorkManager.
     */
    suspend fun retryJob(
        jobId: String,
        allowResubmitUnknownOutcome: Boolean = true
    ): Result<String> = withContext(Dispatchers.IO) {
        val existingJob = jobDao.getJobById(jobId)
            ?: return@withContext Result.failure(IllegalArgumentException("Generation job '$jobId' not found."))

        if (existingJob.status == JobStatus.COMPLETED.name) {
            return@withContext Result.failure(IllegalStateException("Completed job '$jobId' cannot be retried."))
        }

        val currentWorkState = workManagerClient.getWorkInfoStateForUniqueWork(uniqueWorkName(jobId))
        if (currentWorkState == WorkInfo.State.ENQUEUED ||
            currentWorkState == WorkInfo.State.RUNNING ||
            currentWorkState == WorkInfo.State.BLOCKED
        ) {
            return@withContext Result.success(jobId)
        }

        val existingMeta = metadataStore.load(jobId)
        if (existingMeta == null) {
            val msg = "Cannot retry job: original request metadata is unavailable. Re-submit from Text-to-Video Studio."
            jobDao.updateJobStatusAndError(
                jobId = jobId,
                status = JobStatus.FAILED.name,
                progress = existingJob.progress,
                errorCode = "MISSING_REQUEST_METADATA",
                errorMessage = msg,
                retryCount = existingJob.retryCount
            )
            return@withContext Result.failure(IllegalStateException(msg))
        }

        val hasPersistedRemoteHandle = !existingMeta.remoteOperationName.isNullOrBlank() ||
            !existingMeta.remoteDownloadUrl.isNullOrBlank() ||
            !existingJob.remoteResultUrl.isNullOrBlank()

        if (!hasPersistedRemoteHandle &&
            existingMeta.submissionPhase == GenerationSubmissionPhase.SUBMISSION_IN_FLIGHT &&
            !allowResubmitUnknownOutcome
        ) {
            return@withContext Result.failure(
                IllegalStateException("Previous submission outcome is unknown. Explicit user confirmation is required to resubmit.")
            )
        }

        val updatedMeta = if (hasPersistedRemoteHandle) {
            existingMeta.copy(
                isRetryableFailure = true,
                lastErrorCode = null,
                lastErrorMessage = null
            )
        } else {
            // Fresh submission after terminal failure or explicit user-confirmed resubmit of unknown outcome
            existingMeta.copy(
                idempotencyKey = UUID.randomUUID().toString(),
                submissionPhase = GenerationSubmissionPhase.NOT_SUBMITTED,
                isRetryableFailure = true,
                lastErrorCode = null,
                lastErrorMessage = null
            )
        }

        val metaSave = metadataStore.save(updatedMeta)
        if (metaSave.isFailure) {
            return@withContext Result.failure(metaSave.exceptionOrNull() ?: IllegalStateException("Failed saving retry metadata."))
        }

        val nextRetryCount = existingJob.retryCount + 1
        try {
            database.withTransaction {
                jobDao.updateJobStatusAndError(
                    jobId = jobId,
                    status = JobStatus.QUEUED.name,
                    progress = 0f,
                    errorCode = null,
                    errorMessage = null,
                    retryCount = nextRetryCount
                )
            }
            val workRequest = buildWorkRequest(jobId, existingJob.projectId, existingJob.sceneId, updatedMeta.request)
            workManagerClient.enqueueUniqueWork(
                uniqueWorkName = uniqueWorkName(jobId),
                existingWorkPolicy = ExistingWorkPolicy.REPLACE,
                workRequest = workRequest
            )
            Result.success(jobId)
        } catch (e: Exception) {
            val errMsg = "Failed to re-enqueue job: ${e.message ?: "WorkManager error"}"
            runCatching {
                jobDao.updateJobStatusAndError(
                    jobId = jobId,
                    status = JobStatus.FAILED.name,
                    progress = existingJob.progress,
                    errorCode = "RETRY_ENQUEUE_FAILED",
                    errorMessage = errMsg,
                    retryCount = nextRetryCount
                )
            }
            metadataStore.save(
                updatedMeta.copy(
                    submissionPhase = GenerationSubmissionPhase.FAILED_TRANSIENT,
                    lastErrorCode = "RETRY_ENQUEUE_FAILED",
                    lastErrorMessage = errMsg
                )
            )
            Result.failure(e)
        }
    }

    /**
     * Cancels WorkManager unique work AND transitions the Room record distinctly to CANCELLED.
     */
    suspend fun cancelJob(jobId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            workManagerClient.cancelUniqueWork(uniqueWorkName(jobId))
            val existing = jobDao.getJobById(jobId)
            if (existing != null && existing.status != JobStatus.COMPLETED.name) {
                jobDao.updateJobStatusAndError(
                    jobId = jobId,
                    status = JobStatus.CANCELLED.name,
                    progress = existing.progress,
                    errorCode = "CANCELLED_BY_USER",
                    errorMessage = "Cancelled by user",
                    retryCount = existing.retryCount
                )
            }
            val existingMeta = metadataStore.load(jobId)
            if (existingMeta != null && existingMeta.submissionPhase != GenerationSubmissionPhase.COMPLETED) {
                metadataStore.save(
                    existingMeta.copy(
                        submissionPhase = GenerationSubmissionPhase.CANCELLED,
                        isRetryableFailure = true,
                        lastErrorCode = "CANCELLED_BY_USER",
                        lastErrorMessage = "Cancelled by user"
                    )
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to cancel generation job '$jobId': ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Cancels active WorkManager work and deletes sidecar metadata for a deleted project.
     */
    fun cancelAndCleanupProjectJobs(projectId: String) {
        val trimmed = projectId.trim()
        if (trimmed.isEmpty()) return
        runCatching { workManagerClient.cancelAllWorkByTag(projectTag(trimmed)) }
            .onFailure { Log.w(TAG, "Failed cancelling WorkManager tasks for project '$trimmed': ${it.message}") }
        runCatching { metadataStore.deleteForProject(trimmed) }
            .onFailure { Log.w(TAG, "Failed deleting job metadata for project '$trimmed': ${it.message}") }
    }

    /**
     * Startup reconciliation:
     * - Cleans up orphan sidecar `.json` / `.tmp` files whose jobId is absent in Room.
     * - Reconciles active Room jobs against real WorkManager states without double-submitting.
     * - Never auto-resubmits jobs stuck in `SUBMISSION_IN_FLIGHT` with no remote operation handle.
     */
    suspend fun reconcileInterruptedJobs(): JobReconciliationReport = withContext(Dispatchers.IO) {
        val allJobs = jobDao.getAllJobsOnce()
        val validIds = allJobs.mapTo(mutableSetOf()) { it.jobId }
        val orphansCleaned = metadataStore.cleanupOrphans(validIds)

        val activeJobs = allJobs.filter { it.status in ACTIVE_STATUS_NAMES }
        var keptRunning = 0
        var reconciledCompleted = 0
        var reEnqueued = 0
        var markedCancelled = 0
        var markedFailed = 0
        var unknownSubmission = 0

        for (job in activeJobs) {
            val workState = workManagerClient.getWorkInfoStateForUniqueWork(uniqueWorkName(job.jobId))
            when (workState) {
                WorkInfo.State.ENQUEUED,
                WorkInfo.State.RUNNING,
                WorkInfo.State.BLOCKED -> {
                    keptRunning++
                }
                WorkInfo.State.CANCELLED -> {
                    jobDao.updateJobStatusAndError(
                        jobId = job.jobId,
                        status = JobStatus.CANCELLED.name,
                        progress = job.progress,
                        errorCode = "WORK_CANCELLED",
                        errorMessage = "Background generation was cancelled.",
                        retryCount = job.retryCount
                    )
                    metadataStore.load(job.jobId)?.let { meta ->
                        metadataStore.save(
                            meta.copy(
                                submissionPhase = GenerationSubmissionPhase.CANCELLED,
                                lastErrorCode = "WORK_CANCELLED",
                                lastErrorMessage = "Background generation was cancelled."
                            )
                        )
                    }
                    markedCancelled++
                }
                WorkInfo.State.FAILED -> {
                    val code = job.errorCode ?: "WORK_FAILED"
                    val msg = job.errorMessage ?: "Background generation failed before completion."
                    jobDao.updateJobStatusAndError(
                        jobId = job.jobId,
                        status = JobStatus.FAILED.name,
                        progress = job.progress,
                        errorCode = code,
                        errorMessage = msg,
                        retryCount = job.retryCount
                    )
                    markedFailed++
                }
                WorkInfo.State.SUCCEEDED,
                null -> {
                    // Check if a verified asset belonging to THIS exact job already landed on disk
                    val verifiedAsset = findVerifiedAssetForJob(job)
                    if (verifiedAsset != null) {
                        jobDao.insertOrUpdateJob(
                            job.copy(
                                status = JobStatus.COMPLETED.name,
                                progress = 1.0f,
                                localAssetPath = verifiedAsset.absolutePath,
                                errorCode = null,
                                errorMessage = null
                            )
                        )
                        metadataStore.load(job.jobId)?.let { meta ->
                            metadataStore.save(meta.copy(submissionPhase = GenerationSubmissionPhase.COMPLETED))
                        }
                        reconciledCompleted++
                        continue
                    }

                    val meta = metadataStore.load(job.jobId)
                    if (meta == null) {
                        jobDao.updateJobStatusAndError(
                            jobId = job.jobId,
                            status = JobStatus.FAILED.name,
                            progress = job.progress,
                            errorCode = "RECOVERY_METADATA_MISSING",
                            errorMessage = "Interrupted job could not be resumed because its request metadata is missing.",
                            retryCount = job.retryCount
                        )
                        markedFailed++
                        continue
                    }

                    val hasRemoteHandle = !meta.remoteOperationName.isNullOrBlank() ||
                        !meta.remoteDownloadUrl.isNullOrBlank() ||
                        !job.remoteResultUrl.isNullOrBlank()

                    when {
                        meta.submissionPhase == GenerationSubmissionPhase.CANCELLED -> {
                            jobDao.updateJobStatusAndError(
                                jobId = job.jobId,
                                status = JobStatus.CANCELLED.name,
                                progress = job.progress,
                                errorCode = meta.lastErrorCode ?: "CANCELLED_BY_USER",
                                errorMessage = meta.lastErrorMessage ?: "Cancelled by user",
                                retryCount = job.retryCount
                            )
                            markedCancelled++
                        }
                        meta.submissionPhase == GenerationSubmissionPhase.FAILED_PERMANENT -> {
                            jobDao.updateJobStatusAndError(
                                jobId = job.jobId,
                                status = JobStatus.FAILED.name,
                                progress = job.progress,
                                errorCode = meta.lastErrorCode ?: "GENERATION_FAILED",
                                errorMessage = meta.lastErrorMessage ?: "Generation failed permanently.",
                                retryCount = job.retryCount
                            )
                            markedFailed++
                        }
                        !hasRemoteHandle &&
                            (meta.submissionPhase == GenerationSubmissionPhase.SUBMISSION_IN_FLIGHT ||
                                meta.submissionPhase == GenerationSubmissionPhase.SUBMISSION_OUTCOME_UNKNOWN) -> {
                            // Never blindly resubmit after crash between HTTP POST and persisting operation handle
                            val msg = "App restarted before provider returned an operation handle. Tap Retry to resubmit (may create a duplicate remote job)."
                            jobDao.updateJobStatusAndError(
                                jobId = job.jobId,
                                status = JobStatus.FAILED.name,
                                progress = job.progress,
                                errorCode = ERROR_CODE_SUBMISSION_OUTCOME_UNKNOWN,
                                errorMessage = msg,
                                retryCount = job.retryCount
                            )
                            metadataStore.save(
                                meta.copy(
                                    submissionPhase = GenerationSubmissionPhase.SUBMISSION_OUTCOME_UNKNOWN,
                                    isRetryableFailure = true,
                                    lastErrorCode = ERROR_CODE_SUBMISSION_OUTCOME_UNKNOWN,
                                    lastErrorMessage = msg
                                )
                            )
                            unknownSubmission++
                        }
                        hasRemoteHandle || meta.submissionPhase == GenerationSubmissionPhase.NOT_SUBMITTED ||
                            meta.submissionPhase == GenerationSubmissionPhase.FAILED_TRANSIENT -> {
                            // Safe to resume (either never submitted or already holds remote operation/download URL)
                            runCatching {
                                val req = buildWorkRequest(job.jobId, job.projectId, job.sceneId, meta.request)
                                workManagerClient.enqueueUniqueWork(
                                    uniqueWorkName = uniqueWorkName(job.jobId),
                                    existingWorkPolicy = ExistingWorkPolicy.KEEP,
                                    workRequest = req
                                )
                            }.onSuccess {
                                reEnqueued++
                            }.onFailure { err ->
                                jobDao.updateJobStatusAndError(
                                    jobId = job.jobId,
                                    status = JobStatus.FAILED.name,
                                    progress = job.progress,
                                    errorCode = "RECOVERY_ENQUEUE_FAILED",
                                    errorMessage = "Could not reschedule interrupted job: ${err.message}",
                                    retryCount = job.retryCount
                                )
                                markedFailed++
                            }
                        }
                        else -> {
                            jobDao.updateJobStatusAndError(
                                jobId = job.jobId,
                                status = JobStatus.FAILED.name,
                                progress = job.progress,
                                errorCode = "RECOVERY_STATE_UNSUPPORTED",
                                errorMessage = "Interrupted job state could not be reconciled automatically.",
                                retryCount = job.retryCount
                            )
                            markedFailed++
                        }
                    }
                }
            }
        }

        JobReconciliationReport(
            inspectedActiveJobs = activeJobs.size,
            keptRunningJobs = keptRunning,
            reconciledCompletedJobs = reconciledCompleted,
            reEnqueuedJobs = reEnqueued,
            markedCancelledJobs = markedCancelled,
            markedFailedJobs = markedFailed,
            unknownSubmissionJobs = unknownSubmission,
            orphansCleaned = orphansCleaned
        )
    }

    private fun findVerifiedAssetForJob(job: VideoGenerationJobEntity): File? {
        if (job.projectId.isBlank() || job.sceneId.isBlank()) return null
        val savedAsset = assetCache.getSceneAsset(
            projectId = job.projectId,
            sessionId = job.sessionId,
            sceneId = job.sceneId,
            assetId = job.jobId
        ) ?: return null
        if (savedAsset.assetId != job.jobId || savedAsset.mediaSourceType != MediaSourceType.REAL_AI_VIDEO) {
            return null
        }
        val candidate = savedAsset.file
        if (!candidate.exists() || !candidate.isFile) return null
        return candidate.takeIf { assetValidator(it).isValid }
    }

    companion object {
        private const val TAG = "GenerationJobScheduler"
        const val DEFAULT_PROVIDER_NAME = "Google Veo 2 / 3.1 Cloud API"
        const val TAG_ALL_GENERATION_JOBS = "visioncut_video_gen"
        const val INITIAL_BACKOFF_SECONDS = 30L
        const val ERROR_CODE_SUBMISSION_OUTCOME_UNKNOWN = "SUBMISSION_OUTCOME_UNKNOWN"

        val ACTIVE_STATUS_NAMES = listOf(
            JobStatus.QUEUED.name,
            JobStatus.SUBMITTED.name,
            JobStatus.PROCESSING.name,
            JobStatus.DOWNLOADING.name,
            JobStatus.VALIDATING.name
        )

        fun uniqueWorkName(jobId: String): String = "visioncut_gen_job_$jobId"
        fun jobTag(jobId: String): String = "visioncut_gen_job_$jobId"
        fun projectTag(projectId: String): String = "visioncut_gen_project_$projectId"
    }
}
