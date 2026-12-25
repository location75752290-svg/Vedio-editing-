package com.example.engine

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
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
import java.util.UUID

/**
 * Pure worker execution coordinator extracted from [VideoGenerationWorker] so every retry,
 * resumption, crash-window, cancellation, deletion-mid-flight, and transactional-completion
 * branch can be tested deterministically in JVM/Robolectric tests without extra test deps.
 */
internal class VideoGenerationJobProcessor(
    private val context: Context,
    private val database: AppDatabase = AppDatabase.getDatabase(context),
    private val metadataStore: GenerationJobMetadataStore = GenerationJobMetadataStore(context),
    private val provider: RealVideoGenerationProvider = RealVideoGenerationProvider(context),
    private val assetCache: TextToVideoAssetCache = TextToVideoAssetCache(context),
    private val pollDelayMs: Long = 1000L,
    private val maxPollCount: Int = 60,
    private val maxRetryAttempts: Int = MAX_RETRY_ATTEMPTS,
    private val assetValidator: (File) -> VideoAssetValidator.ValidationResult = { file ->
        VideoAssetValidator.validateVideoFile(file, autoDeleteIfCorrupt = true)
    },
    private val isStoppedCheck: () -> Boolean = { false },
    private val onProgressUpdate: suspend (Float) -> Unit = {}
) {
    private val jobDao = database.videoGenerationJobDao()
    private val projectDao = database.textToVideoDao()
    private val gson = Gson()

    data class ExecutionInput(
        val jobId: String,
        val projectId: String,
        val sceneId: String,
        val prompt: String,
        val style: String,
        val aspectRatio: String,
        val durationSeconds: Float,
        val cameraMotion: String,
        val runAttemptCount: Int
    )

    sealed class Outcome {
        data class Success(val outputUri: String, val jobId: String) : Outcome()
        data class Retry(val errorCode: String, val errorMessage: String) : Outcome()
        data class Failure(val errorCode: String, val errorMessage: String, val cancelled: Boolean = false) : Outcome()
    }

    suspend fun execute(input: ExecutionInput): Outcome {
        val jobId = input.jobId.trim()
        if (jobId.isEmpty()) {
            return Outcome.Failure("INVALID_JOB_ID", "Generation job ID is missing.")
        }

        // Load latest Room row; if absent (e.g., deleted project), abort without reviving
        var latestJob = jobDao.getJobById(jobId)
        if (latestJob == null) {
            Log.i(TAG, "Job '$jobId' no longer exists in Room; aborting worker without recreating row.")
            metadataStore.delete(jobId)
            return Outcome.Failure("JOB_DELETED", "Generation job was deleted before execution.", cancelled = true)
        }
        if (latestJob.status == JobStatus.CANCELLED.name || isStoppedCheck()) {
            return handleCancellation(latestJob, metadataStore.load(jobId))
        }
        if (latestJob.status == JobStatus.COMPLETED.name && !latestJob.localAssetPath.isNullOrBlank()) {
            return Outcome.Success(latestJob.localAssetPath!!, jobId)
        }

        // Load or reconstruct request metadata safely
        val storedMeta = metadataStore.load(jobId)
        val request = storedMeta?.request ?: VideoGenerationRequest(
            prompt = input.prompt.trim(),
            style = input.style.ifBlank { "Cinematic" },
            aspectRatio = input.aspectRatio.ifBlank { "16:9" },
            duration = input.durationSeconds,
            cameraMotion = input.cameraMotion.ifBlank { "Dolly In" }
        )
        if (request.prompt.isBlank()) {
            return markPermanentFailure(
                jobId = jobId,
                meta = storedMeta,
                errorCode = "MISSING_PROMPT",
                errorMessage = "Generation request prompt is empty."
            )
        }

        var metadata = storedMeta ?: VideoGenerationJobMetadata(
            jobId = jobId,
            projectId = latestJob.projectId.ifBlank { input.projectId },
            sceneId = latestJob.sceneId.ifBlank { input.sceneId },
            provider = latestJob.provider,
            request = request,
            idempotencyKey = UUID.randomUUID().toString(),
            submissionPhase = GenerationSubmissionPhase.NOT_SUBMITTED
        )
        if (storedMeta == null) {
            metadataStore.save(metadata)
        }

        // Validate provider configuration
        if (!provider.isConfigured()) {
            return markPermanentFailure(
                jobId = jobId,
                meta = metadata,
                errorCode = "PROVIDER_NOT_CONFIGURED",
                errorMessage = "Video AI Provider Not Configured in Secrets."
            )
        }

        val effectiveProjectId = latestJob.projectId.ifBlank { input.projectId }
        val effectiveSceneId = latestJob.sceneId.ifBlank { input.sceneId }

        try {
            // Check persisted handles to prevent duplicate remote submission across retries/restarts
            var downloadUrl = metadata.remoteDownloadUrl?.takeIf { it.isNotBlank() }
                ?: latestJob.remoteResultUrl?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            var operationName = metadata.remoteOperationName?.takeIf { it.isNotBlank() }
                ?: latestJob.remoteResultUrl?.takeIf { it.isNotBlank() && !it.startsWith("http://") && !it.startsWith("https://") }

            // Phase A: Submit ONLY when no remote handle exists AND not caught in crash window
            if (downloadUrl == null && operationName == null) {
                if (metadata.submissionPhase == GenerationSubmissionPhase.SUBMISSION_IN_FLIGHT ||
                    metadata.submissionPhase == GenerationSubmissionPhase.SUBMISSION_OUTCOME_UNKNOWN
                ) {
                    val msg = "Previous submission may have reached the provider before interruption. Tap Retry to resubmit (may create a duplicate remote job)."
                    jobDao.updateJobStatusAndError(
                        jobId = jobId,
                        status = JobStatus.FAILED.name,
                        progress = latestJob.progress,
                        errorCode = GenerationJobScheduler.ERROR_CODE_SUBMISSION_OUTCOME_UNKNOWN,
                        errorMessage = msg,
                        retryCount = latestJob.retryCount
                    )
                    metadataStore.save(
                        metadata.copy(
                            submissionPhase = GenerationSubmissionPhase.SUBMISSION_OUTCOME_UNKNOWN,
                            isRetryableFailure = true,
                            lastErrorCode = GenerationJobScheduler.ERROR_CODE_SUBMISSION_OUTCOME_UNKNOWN,
                            lastErrorMessage = msg
                        )
                    )
                    return Outcome.Failure(GenerationJobScheduler.ERROR_CODE_SUBMISSION_OUTCOME_UNKNOWN, msg)
                }

                // Re-check cancellation/deletion immediately before remote submission
                latestJob = jobDao.getJobById(jobId) ?: return abortDeletedJob(jobId)
                if (latestJob.status == JobStatus.CANCELLED.name || isStoppedCheck()) {
                    return handleCancellation(latestJob, metadata)
                }

                // Persist SUBMISSION_IN_FLIGHT BEFORE calling remote POST
                metadata = metadata.copy(submissionPhase = GenerationSubmissionPhase.SUBMISSION_IN_FLIGHT)
                val inFlightSave = metadataStore.save(metadata)
                if (inFlightSave.isFailure) {
                    return handleTransientOrTerminalError(
                        jobId = jobId,
                        meta = metadata,
                        runAttemptCount = input.runAttemptCount,
                        nonTerminalStatus = JobStatus.QUEUED,
                        progress = PROGRESS_QUEUED,
                        errorCode = "METADATA_WRITE_FAILED",
                        errorMessage = "Could not record submission state before calling provider: ${inFlightSave.exceptionOrNull()?.message}",
                        isRetryable = true
                    )
                }
                jobDao.updateJobStatusAndError(
                    jobId = jobId,
                    status = JobStatus.SUBMITTED.name,
                    progress = PROGRESS_SUBMITTED,
                    errorCode = null,
                    errorMessage = null,
                    retryCount = latestJob.retryCount
                )
                onProgressUpdate(PROGRESS_SUBMITTED)

                val submitRes = provider.submitLongRunningOperation(request, metadata.idempotencyKey)
                if (submitRes.isFailure) {
                    val err = submitRes.exceptionOrNull()
                    val videoErr = err as? VideoProviderException
                    val isRetryable = videoErr?.isRetryable ?: (err is IOException)
                    val code = videoErr?.errorCode ?: "SUBMISSION_ERROR"
                    val msg = err?.localizedMessage ?: "Submission failed"

                    // If request definitely did not reach accepted state (e.g. HTTP 4xx/429/5xx), safe to clear IN_FLIGHT
                    val resetMeta = if (videoErr?.httpCode != null) {
                        metadata.copy(submissionPhase = GenerationSubmissionPhase.NOT_SUBMITTED)
                    } else if (isRetryable) {
                        // Ambiguous network error during POST: guard against blind auto-resubmission!
                        metadata.copy(
                            submissionPhase = GenerationSubmissionPhase.SUBMISSION_OUTCOME_UNKNOWN,
                            isRetryableFailure = true,
                            lastErrorCode = GenerationJobScheduler.ERROR_CODE_SUBMISSION_OUTCOME_UNKNOWN,
                            lastErrorMessage = "Network error during submission; outcome unknown ($msg). Tap Retry to resubmit."
                        )
                    } else {
                        metadata.copy(submissionPhase = GenerationSubmissionPhase.FAILED_PERMANENT)
                    }

                    if (videoErr?.httpCode == null && isRetryable) {
                        metadataStore.save(resetMeta)
                        jobDao.updateJobStatusAndError(
                            jobId = jobId,
                            status = JobStatus.FAILED.name,
                            progress = PROGRESS_SUBMITTED,
                            errorCode = GenerationJobScheduler.ERROR_CODE_SUBMISSION_OUTCOME_UNKNOWN,
                            errorMessage = resetMeta.lastErrorMessage,
                            retryCount = latestJob.retryCount
                        )
                        return Outcome.Failure(
                            GenerationJobScheduler.ERROR_CODE_SUBMISSION_OUTCOME_UNKNOWN,
                            resetMeta.lastErrorMessage ?: msg
                        )
                    }

                    return handleTransientOrTerminalError(
                        jobId = jobId,
                        meta = resetMeta,
                        runAttemptCount = input.runAttemptCount,
                        nonTerminalStatus = JobStatus.QUEUED,
                        progress = PROGRESS_QUEUED,
                        errorCode = code,
                        errorMessage = msg,
                        isRetryable = isRetryable
                    )
                }

                // Immediately persist real server operation handle in BOTH sidecar and Room
                operationName = submitRes.getOrThrow()
                metadata = metadata.copy(
                    submissionPhase = GenerationSubmissionPhase.REMOTE_OPERATION_ACCEPTED,
                    remoteOperationName = operationName,
                    lastErrorCode = null,
                    lastErrorMessage = null
                )
                val opSave = metadataStore.save(metadata)
                if (opSave.isFailure) {
                    Log.w(TAG, "Sidecar save failed after receiving operation '$operationName'; Room still receives handle.")
                }
                latestJob = jobDao.getJobById(jobId) ?: return abortDeletedJob(jobId)
                if (latestJob.status == JobStatus.CANCELLED.name || isStoppedCheck()) {
                    return handleCancellation(latestJob, metadata)
                }
                jobDao.updateJobState(
                    jobId = jobId,
                    status = JobStatus.PROCESSING.name,
                    progress = PROGRESS_PROCESSING,
                    remoteResultUrl = operationName,
                    errorCode = null,
                    errorMessage = null,
                    retryCount = latestJob.retryCount
                )
                onProgressUpdate(PROGRESS_PROCESSING)
            }

            // Phase B: Poll persisted operation handle if download URL is not yet persisted
            if (downloadUrl == null) {
                val activeOp = operationName
                    ?: return markPermanentFailure(
                        jobId = jobId,
                        meta = metadata,
                        errorCode = "INVALID_OPERATION",
                        errorMessage = "Missing remote operation handle."
                    )

                latestJob = jobDao.getJobById(jobId) ?: return abortDeletedJob(jobId)
                if (latestJob.status == JobStatus.CANCELLED.name || isStoppedCheck()) {
                    return handleCancellation(latestJob, metadata)
                }
                jobDao.updateJobRemoteHandle(jobId, JobStatus.PROCESSING.name, PROGRESS_PROCESSING, activeOp)
                onProgressUpdate(PROGRESS_PROCESSING)

                var pollCount = 0
                while (downloadUrl == null) {
                    latestJob = jobDao.getJobById(jobId) ?: return abortDeletedJob(jobId)
                    if (latestJob.status == JobStatus.CANCELLED.name || isStoppedCheck()) {
                        return handleCancellation(latestJob, metadata)
                    }

                    when (val pollRes = provider.pollOperation(activeOp)) {
                        RemoteOperationPollResult.Processing -> {
                            pollCount++
                            if (pollCount > maxPollCount) {
                                return handleTransientOrTerminalError(
                                    jobId = jobId,
                                    meta = metadata,
                                    runAttemptCount = input.runAttemptCount,
                                    nonTerminalStatus = JobStatus.PROCESSING,
                                    progress = PROGRESS_PROCESSING,
                                    errorCode = "POLL_TIMEOUT",
                                    errorMessage = "Generation still processing after $maxPollCount polls; retrying check.",
                                    isRetryable = true
                                )
                            }
                            if (pollDelayMs > 0L) delay(pollDelayMs)
                        }
                        is RemoteOperationPollResult.Completed -> {
                            downloadUrl = pollRes.videoUri
                            metadata = metadata.copy(
                                submissionPhase = GenerationSubmissionPhase.DOWNLOAD_READY,
                                remoteOperationName = activeOp,
                                remoteDownloadUrl = downloadUrl,
                                lastErrorCode = null,
                                lastErrorMessage = null
                            )
                            metadataStore.save(metadata)
                            jobDao.updateJobRemoteHandle(jobId, JobStatus.DOWNLOADING.name, PROGRESS_DOWNLOADING, downloadUrl)
                            onProgressUpdate(PROGRESS_DOWNLOADING)
                        }
                        RemoteOperationPollResult.Cancelled -> {
                            return handleCancellation(latestJob, metadata)
                        }
                        is RemoteOperationPollResult.TransientError -> {
                            return handleTransientOrTerminalError(
                                jobId = jobId,
                                meta = metadata,
                                runAttemptCount = input.runAttemptCount,
                                nonTerminalStatus = JobStatus.PROCESSING,
                                progress = PROGRESS_PROCESSING,
                                errorCode = pollRes.errorCode,
                                errorMessage = pollRes.errorMessage,
                                isRetryable = true
                            )
                        }
                        is RemoteOperationPollResult.Failed -> {
                            return handleTransientOrTerminalError(
                                jobId = jobId,
                                meta = metadata,
                                runAttemptCount = input.runAttemptCount,
                                nonTerminalStatus = JobStatus.PROCESSING,
                                progress = PROGRESS_PROCESSING,
                                errorCode = pollRes.errorCode,
                                errorMessage = pollRes.errorMessage,
                                isRetryable = pollRes.isRetryable
                            )
                        }
                    }
                }
            }

            // Phase C: Download from persisted URL
            latestJob = jobDao.getJobById(jobId) ?: return abortDeletedJob(jobId)
            if (latestJob.status == JobStatus.CANCELLED.name || isStoppedCheck()) {
                return handleCancellation(latestJob, metadata)
            }
            jobDao.updateJobRemoteHandle(jobId, JobStatus.DOWNLOADING.name, PROGRESS_DOWNLOADING, downloadUrl)
            onProgressUpdate(PROGRESS_DOWNLOADING)

            val tempFile = File(context.cacheDir, "veo_${jobId}.mp4")
            val dlRes = provider.downloadFromUrl(downloadUrl, tempFile)
            if (dlRes.isFailure) {
                tempFile.delete()
                val err = dlRes.exceptionOrNull()
                val videoErr = err as? VideoProviderException
                val isRetryable = videoErr?.isRetryable ?: (err is IOException)
                val code = videoErr?.errorCode ?: "DOWNLOAD_ERROR"
                val msg = err?.localizedMessage ?: "Download failed"
                return handleTransientOrTerminalError(
                    jobId = jobId,
                    meta = metadata,
                    runAttemptCount = input.runAttemptCount,
                    nonTerminalStatus = JobStatus.DOWNLOADING,
                    progress = PROGRESS_DOWNLOADING,
                    errorCode = code,
                    errorMessage = msg,
                    isRetryable = isRetryable
                )
            }

            // Phase D: Explicit validation before attaching asset
            latestJob = jobDao.getJobById(jobId) ?: run {
                tempFile.delete()
                return abortDeletedJob(jobId)
            }
            if (latestJob.status == JobStatus.CANCELLED.name || isStoppedCheck()) {
                tempFile.delete()
                return handleCancellation(latestJob, metadata)
            }
            jobDao.updateJobProgress(jobId, JobStatus.VALIDATING.name, PROGRESS_VALIDATING)
            onProgressUpdate(PROGRESS_VALIDATING)

            val validation = assetValidator(tempFile)
            if (!validation.isValid) {
                tempFile.delete()
                return markPermanentFailure(
                    jobId = jobId,
                    meta = metadata,
                    errorCode = "CORRUPT_ASSET",
                    errorMessage = "Validation failed: ${validation.errorMessage}"
                )
            }

            // Save validated file into persistent scene cache
            val cachedFile = assetCache.saveSceneVideo(effectiveProjectId, effectiveSceneId, tempFile)
            tempFile.delete()
            val sceneAsset = SceneAsset(
                assetId = jobId,
                projectId = effectiveProjectId,
                sessionId = latestJob.sessionId,
                sceneId = effectiveSceneId,
                file = cachedFile,
                mediaSourceType = MediaSourceType.REAL_AI_VIDEO,
                provider = latestJob.provider,
                engine = "veo-2.0-generate-001",
                durationSeconds = request.duration,
                isValid = true
            )
            assetCache.saveSceneAssetMetadata(sceneAsset)

            // Phase E: Transactional completion commit (job + parent TextToVideoProject scene)
            val txOutcome = database.withTransaction {
                val freshJob = jobDao.getJobById(jobId)
                    ?: return@withTransaction Outcome.Failure("JOB_DELETED", "Project or job was deleted before completion.", cancelled = true)
                if (freshJob.status == JobStatus.CANCELLED.name || isStoppedCheck()) {
                    return@withTransaction Outcome.Failure("CANCELLED_BY_USER", "Cancelled before completion.", cancelled = true)
                }

                if (effectiveProjectId.isNotBlank()) {
                    val projectEntity = projectDao.getProjectById(effectiveProjectId)
                    if (projectEntity != null) {
                        val project = gson.fromJson(projectEntity.projectJson, TextToVideoProject::class.java)
                            ?: throw IllegalStateException("Corrupted Text-to-Video project JSON for '$effectiveProjectId'")
                        val updatedScenes = project.scenes.map { sc ->
                            if (sc.id == effectiveSceneId) {
                                sc.copy(
                                    isVisualReady = true,
                                    generatedMediaUri = cachedFile.absolutePath,
                                    mediaSourceType = MediaSourceType.REAL_AI_VIDEO,
                                    mediaLabel = "REAL AI VIDEO",
                                    providerInfo = latestJob.provider,
                                    isNativeVideo = true,
                                    generationError = null
                                )
                            } else {
                                sc
                            }
                        }
                        val updatedProject = project.copy(
                            scenes = updatedScenes,
                            updatedAt = System.currentTimeMillis()
                        )
                        projectDao.insertProject(
                            projectEntity.copy(
                                sceneCount = updatedScenes.size,
                                projectJson = gson.toJson(updatedProject),
                                lastModifiedMs = updatedProject.updatedAt
                            )
                        )
                    }
                }

                jobDao.insertOrUpdateJob(
                    freshJob.copy(
                        status = JobStatus.COMPLETED.name,
                        progress = PROGRESS_COMPLETED,
                        remoteResultUrl = downloadUrl,
                        localAssetPath = cachedFile.absolutePath,
                        errorCode = null,
                        errorMessage = null
                    )
                )
                Outcome.Success(cachedFile.absolutePath, jobId)
            }

            return when (txOutcome) {
                is Outcome.Success -> {
                    metadataStore.save(
                        metadata.copy(
                            submissionPhase = GenerationSubmissionPhase.COMPLETED,
                            remoteOperationName = operationName,
                            remoteDownloadUrl = downloadUrl,
                            lastErrorCode = null,
                            lastErrorMessage = null
                        )
                    )
                    onProgressUpdate(PROGRESS_COMPLETED)
                    txOutcome
                }
                is Outcome.Failure -> {
                    if (txOutcome.errorCode == "JOB_DELETED") {
                        cachedFile.delete()
                        metadataStore.delete(jobId)
                    }
                    txOutcome
                }
                is Outcome.Retry -> txOutcome
            }
        } catch (e: Exception) {
            Log.e(TAG, "Worker exception for job '$jobId': ${e.message}", e)
            val isIo = e is IOException
            return handleTransientOrTerminalError(
                jobId = jobId,
                meta = metadata,
                runAttemptCount = input.runAttemptCount,
                nonTerminalStatus = JobStatus.PROCESSING,
                progress = latestJob?.progress ?: PROGRESS_PROCESSING,
                errorCode = if (isIo) "IO_ERROR" else "UNEXPECTED_ERROR",
                errorMessage = e.localizedMessage ?: "Unexpected generation failure",
                isRetryable = isIo
            )
        }
    }

    private suspend fun abortDeletedJob(jobId: String): Outcome {
        metadataStore.delete(jobId)
        return Outcome.Failure("JOB_DELETED", "Generation job was deleted while running.", cancelled = true)
    }

    private suspend fun handleCancellation(
        job: VideoGenerationJobEntity,
        meta: VideoGenerationJobMetadata?
    ): Outcome {
        jobDao.updateJobStatusAndError(
            jobId = job.jobId,
            status = JobStatus.CANCELLED.name,
            progress = job.progress,
            errorCode = "CANCELLED_BY_USER",
            errorMessage = "Cancelled by user",
            retryCount = job.retryCount
        )
        if (meta != null) {
            metadataStore.save(
                meta.copy(
                    submissionPhase = GenerationSubmissionPhase.CANCELLED,
                    isRetryableFailure = true,
                    lastErrorCode = "CANCELLED_BY_USER",
                    lastErrorMessage = "Cancelled by user"
                )
            )
        }
        return Outcome.Failure("CANCELLED_BY_USER", "Cancelled by user", cancelled = true)
    }

    private suspend fun handleTransientOrTerminalError(
        jobId: String,
        meta: VideoGenerationJobMetadata,
        runAttemptCount: Int,
        nonTerminalStatus: JobStatus,
        progress: Float,
        errorCode: String,
        errorMessage: String,
        isRetryable: Boolean
    ): Outcome {
        val freshJob = jobDao.getJobById(jobId) ?: return abortDeletedJob(jobId)
        if (freshJob.status == JobStatus.CANCELLED.name || isStoppedCheck()) {
            return handleCancellation(freshJob, meta)
        }

        val canRetry = isRetryable && runAttemptCount < maxRetryAttempts
        if (canRetry) {
            val nextRetryCount = maxOf(freshJob.retryCount + 1, runAttemptCount + 1)
            val pendingMsg = "Retry pending ($nextRetryCount/$maxRetryAttempts): $errorMessage"
            // NEVER mark FAILED before a scheduled retry is actually attempted
            jobDao.updateJobStatusAndError(
                jobId = jobId,
                status = nonTerminalStatus.name,
                progress = progress,
                errorCode = errorCode,
                errorMessage = pendingMsg,
                retryCount = nextRetryCount
            )
            metadataStore.save(
                meta.copy(
                    submissionPhase = if (meta.remoteOperationName != null || meta.remoteDownloadUrl != null) {
                        meta.submissionPhase
                    } else {
                        GenerationSubmissionPhase.FAILED_TRANSIENT
                    },
                    isRetryableFailure = true,
                    lastErrorCode = errorCode,
                    lastErrorMessage = pendingMsg
                )
            )
            return Outcome.Retry(errorCode, pendingMsg)
        }

        return markPermanentFailure(
            jobId = jobId,
            meta = meta,
            errorCode = errorCode,
            errorMessage = errorMessage
        )
    }

    private suspend fun markPermanentFailure(
        jobId: String,
        meta: VideoGenerationJobMetadata?,
        errorCode: String,
        errorMessage: String
    ): Outcome {
        val freshJob = jobDao.getJobById(jobId) ?: return abortDeletedJob(jobId)
        if (freshJob.status == JobStatus.CANCELLED.name) {
            return handleCancellation(freshJob, meta)
        }
        jobDao.updateJobStatusAndError(
            jobId = jobId,
            status = JobStatus.FAILED.name,
            progress = freshJob.progress,
            errorCode = errorCode,
            errorMessage = errorMessage,
            retryCount = freshJob.retryCount
        )
        if (meta != null) {
            metadataStore.save(
                meta.copy(
                    submissionPhase = GenerationSubmissionPhase.FAILED_PERMANENT,
                    isRetryableFailure = false,
                    lastErrorCode = errorCode,
                    lastErrorMessage = errorMessage
                )
            )
        }
        return Outcome.Failure(errorCode, errorMessage)
    }

    companion object {
        private const val TAG = "VideoGenJobProcessor"
        const val MAX_RETRY_ATTEMPTS = 3
        const val PROGRESS_QUEUED = 0.0f
        const val PROGRESS_SUBMITTED = 0.05f
        const val PROGRESS_PROCESSING = 0.15f
        const val PROGRESS_DOWNLOADING = 0.85f
        const val PROGRESS_VALIDATING = 0.95f
        const val PROGRESS_COMPLETED = 1.0f
    }
}

/**
 * WorkManager CoroutineWorker delegating execution to [VideoGenerationJobProcessor].
 */
class VideoGenerationWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val jobId = inputData.getString(KEY_JOB_ID) ?: return Result.failure(
            workDataOf(KEY_ERROR to "Missing job ID")
        )
        val processor = VideoGenerationJobProcessor(
            context = applicationContext,
            isStoppedCheck = { isStopped },
            onProgressUpdate = { progress ->
                runCatching { setProgress(workDataOf(KEY_PROGRESS to progress)) }
            }
        )
        val outcome = processor.execute(
            VideoGenerationJobProcessor.ExecutionInput(
                jobId = jobId,
                projectId = inputData.getString(KEY_PROJECT_ID).orEmpty(),
                sceneId = inputData.getString(KEY_SCENE_ID).orEmpty(),
                prompt = inputData.getString(KEY_PROMPT).orEmpty(),
                style = inputData.getString(KEY_STYLE).orEmpty().ifBlank { "Cinematic" },
                aspectRatio = inputData.getString(KEY_RATIO).orEmpty().ifBlank { "16:9" },
                durationSeconds = inputData.getFloat(KEY_DURATION, 4.0f),
                cameraMotion = inputData.getString(KEY_CAMERA).orEmpty().ifBlank { "Dolly In" },
                runAttemptCount = runAttemptCount
            )
        )
        return when (outcome) {
            is VideoGenerationJobProcessor.Outcome.Success -> Result.success(
                workDataOf(
                    KEY_OUTPUT_URI to outcome.outputUri,
                    KEY_JOB_ID to outcome.jobId
                )
            )
            is VideoGenerationJobProcessor.Outcome.Retry -> Result.retry()
            is VideoGenerationJobProcessor.Outcome.Failure -> Result.failure(
                workDataOf(
                    KEY_ERROR to outcome.errorMessage,
                    KEY_ERROR_CODE to outcome.errorCode
                )
            )
        }
    }

    companion object {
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
        const val KEY_ERROR_CODE = "key_error_code"
    }
}
