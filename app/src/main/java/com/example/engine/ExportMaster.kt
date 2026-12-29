package com.example.engine

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val COPY_BUFFER_SIZE_BYTES = 64 * 1024
private const val STORAGE_SAFETY_BUFFER_BYTES = 16L * 1024L * 1024L
internal const val GALLERY_RELATIVE_PATH = "Movies/StoryForge/"

/**
 * Typed failure reasons for the Gallery Save pipeline.
 */
enum class GalleryExportError {
    MISSING_SOURCE_URI,
    SOURCE_UNREADABLE,
    INVALID_VIDEO_ASSET,
    INSUFFICIENT_STORAGE,
    STORAGE_PERMISSION_REQUIRED,
    MEDIASTORE_INSERT_FAILED,
    MEDIASTORE_WRITE_FAILED,
    BYTE_COUNT_MISMATCH,
    MEDIASTORE_VERIFICATION_FAILED,
    MEDIASTORE_FINALIZE_FAILED,
    CANCELLED,
    INTERNAL_ERROR
}

/**
 * Typed exception carrying a [GalleryExportError] code.
 */
class GalleryExportException(
    val errorCode: GalleryExportError,
    override val message: String,
    cause: Throwable? = null
) : IOException(message, cause)

/**
 * Result structure returned by verified MediaStore gallery export
 */
data class GalleryExportResult(
    val success: Boolean,
    val contentUri: Uri? = null,
    val fileSizeBytes: Long = 0L,
    val relativePath: String = "${Environment.DIRECTORY_MOVIES}/StoryForge/",
    val displayName: String = "",
    val errorMessage: String? = null,
    val errorCode: GalleryExportError? = null
)

/**
 * Sanitizes a user or project title into a safe filename token without path traversal characters.
 */
internal fun sanitizeExportFileToken(
    rawTitle: String,
    fallback: String = "Project",
    maxLength: Int = 64
): String {
    val cleaned = rawTitle
        .replace("..", "_")
        .replace(Regex("[/\\\\\\p{Cntrl}]"), "_")
        .replace(Regex("[^a-zA-Z0-9_-]"), "_")
        .replace(Regex("_+"), "_")
        .trim('_', '-')
        .take(maxLength.coerceAtLeast(1))
        .trimEnd('_', '-')
    return cleaned.ifBlank { fallback }
}

/**
 * Returns the runtime storage permission required to save videos to Gallery on the given API level,
 * or null on Android 10 (API 29) and newer where Scoped Storage needs no storage permission.
 */
fun requiredGalleryWritePermission(sdkInt: Int = Build.VERSION.SDK_INT): String? {
    return if (sdkInt < Build.VERSION_CODES.Q) {
        Manifest.permission.WRITE_EXTERNAL_STORAGE
    } else {
        null
    }
}

/**
 * Checks whether the app currently holds the legacy storage permission needed on API 24–28.
 * Always returns true on Android 10 (API 29) and newer.
 */
fun hasLegacyGalleryWritePermission(
    context: Context,
    sdkInt: Int = Build.VERSION.SDK_INT
): Boolean {
    val required = requiredGalleryWritePermission(sdkInt) ?: return true
    return ContextCompat.checkSelfPermission(context, required) == PackageManager.PERMISSION_GRANTED
}

/**
 * ExportMaster: Enterprise-grade background & foreground video export engine.
 * 
 * 1. WorkManager for background rendering
 * 2. Foreground Notification with live progress bar and cancel action
 * 3. Verified Auto-Save to Gallery via MediaStore (Full Scoped Storage & IS_PENDING handling)
 * 4. Resume & recovery after app kill
 */
class ExportMaster(private val context: Context) {

    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    private val jobsLock = Any()

    companion object {
        const val TAG = "ExportMaster"
        const val PREFS_NAME = "visioncut_export_master_prefs"
        const val KEY_ACTIVE_JOBS = "active_export_jobs_json"
        const val NOTIFICATION_CHANNEL_ID = "visioncut_export_channel"
        const val NOTIFICATION_CHANNEL_NAME = "Video Export Engine"
        const val WORK_TAG_PREFIX = "export_job_"
        const val PROJECT_TAG_PREFIX = "export_project_"
        const val ALL_EXPORTS_TAG = "storyforge_all_exports"
        private const val DEDUP_WINDOW_MS = 15_000L

        @Volatile
        private var INSTANCE: ExportMaster? = null

        fun getInstance(context: Context): ExportMaster {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ExportMaster(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    init {
        createNotificationChannel(context)
        cleanupCompletedJobs()
    }

    /**
     * Direct suspend source-copy export with validation and verified MediaStore Gallery save.
     * Never substitutes a demo/sample video and always deletes its temporary file in `finally`.
     */
    suspend fun exportAndSaveToGallery(
        projectTitle: String,
        inputUriString: String,
        resolution: String = "1080p Full HD",
        framerate: String = "60fps (Smooth)",
        codec: String = "H.264 (AVC)",
        filterName: String = "Normal",
        onProgress: (progress: Float, status: String) -> Unit = { _, _ -> }
    ): GalleryExportResult = exportAndSaveToGalleryInternal(
        projectTitle = projectTitle,
        inputUriString = inputUriString,
        resolution = resolution,
        framerate = framerate,
        codec = codec,
        filterName = filterName,
        onProgress = onProgress
    )

    internal suspend fun exportAndSaveToGalleryInternal(
        projectTitle: String,
        inputUriString: String,
        resolution: String = "1080p Full HD",
        framerate: String = "60fps (Smooth)",
        codec: String = "H.264 (AVC)",
        filterName: String = "Normal",
        onProgress: (progress: Float, status: String) -> Unit = { _, _ -> },
        sdkInt: Int = Build.VERSION.SDK_INT,
        contentResolverOverride: ContentResolver? = null,
        storagePermissionCheck: (Context, Int) -> Boolean = ::hasLegacyGalleryWritePermission,
        availableBytesProvider: (File) -> Long? = ::queryUsableBytes,
        assetValidator: (File) -> VideoAssetValidator.ValidationResult = { file ->
            VideoAssetValidator.validateVideoFile(file, autoDeleteIfCorrupt = false)
        }
    ): GalleryExportResult = withContext(Dispatchers.IO) {
        Log.i(
            TAG,
            "[GallerySave] Starting source-copy save for '$projectTitle' | Input: '$inputUriString' | Target: $resolution @ $framerate ($codec, filter=$filterName)"
        )

        if (inputUriString.isBlank()) {
            val err = "No source video URI was provided for Gallery save."
            Log.e(TAG, "[GallerySave] FAILURE: $err")
            return@withContext GalleryExportResult(
                success = false,
                errorMessage = err,
                errorCode = GalleryExportError.MISSING_SOURCE_URI
            )
        }

        if (!storagePermissionCheck(context, sdkInt)) {
            val err = "Storage permission is required to save videos to Gallery on this Android version."
            Log.e(TAG, "[GallerySave] FAILURE: $err")
            return@withContext GalleryExportResult(
                success = false,
                errorMessage = err,
                errorCode = GalleryExportError.STORAGE_PERMISSION_REQUIRED
            )
        }

        val tempOutputDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeTitle = sanitizeExportFileToken(projectTitle, fallback = "Project")
        val uniqueSuffix = UUID.randomUUID().toString().take(8)
        val tempFile = File(tempOutputDir, "RENDER_${safeTitle}_${timeStamp}_$uniqueSuffix.mp4")
        val displayName = "StoryForge_${safeTitle}_$timeStamp.mp4"

        try {
            onProgress(0.15f, "Checking source video and available storage...")
            writeExportOutputFileInternal(
                context = context,
                inputUriStr = inputUriString,
                destinationFile = tempFile,
                contentResolverOverride = contentResolverOverride,
                availableBytesProvider = availableBytesProvider
            )

            val fileSize = if (tempFile.exists()) tempFile.length() else 0L
            if (!tempFile.exists() || fileSize <= 0L) {
                val err = "Copied video file is missing or empty (0 bytes)."
                Log.e(TAG, "[GallerySave] FAILURE: $err")
                return@withContext GalleryExportResult(
                    success = false,
                    errorMessage = err,
                    errorCode = GalleryExportError.SOURCE_UNREADABLE
                )
            }

            onProgress(0.65f, "Validating video stream and saving to Gallery...")

            val saveResult = saveVideoToMediaStoreInternal(
                context = context,
                sourceFile = tempFile,
                projectTitle = projectTitle,
                sdkInt = sdkInt,
                contentResolverOverride = contentResolverOverride,
                storagePermissionCheck = storagePermissionCheck,
                assetValidator = assetValidator,
                displayNameOverride = displayName
            )

            if (saveResult.isSuccess) {
                val uri = saveResult.getOrThrow()
                onProgress(1.0f, "Video saved and verified in Gallery!")
                Log.i(TAG, "[GallerySave] SUCCESS: uri=$uri, bytes=$fileSize")
                GalleryExportResult(
                    success = true,
                    contentUri = uri,
                    fileSizeBytes = fileSize,
                    relativePath = GALLERY_RELATIVE_PATH,
                    displayName = displayName,
                    errorCode = null
                )
            } else {
                val exception = saveResult.exceptionOrNull()
                val errorCode = (exception as? GalleryExportException)?.errorCode
                    ?: GalleryExportError.INTERNAL_ERROR
                val err = exception?.message ?: "Failed saving video to MediaStore."
                Log.e(TAG, "[GallerySave] FAILURE ($errorCode): $err", exception)
                GalleryExportResult(
                    success = false,
                    errorMessage = err,
                    errorCode = errorCode
                )
            }
        } catch (e: CancellationException) {
            Log.i(TAG, "[GallerySave] CANCELLED for '$projectTitle'")
            throw e
        } catch (e: GalleryExportException) {
            Log.e(TAG, "[GallerySave] FAILURE (${e.errorCode}): ${e.message}", e)
            GalleryExportResult(
                success = false,
                errorMessage = e.message,
                errorCode = e.errorCode
            )
        } catch (e: Exception) {
            val err = e.localizedMessage ?: "Export exception: $e"
            Log.e(TAG, "[GallerySave] FAILURE: $err", e)
            GalleryExportResult(
                success = false,
                errorMessage = err,
                errorCode = GalleryExportError.INTERNAL_ERROR
            )
        } finally {
            safeDeleteTempFile(tempFile)
        }
    }

    /**
     * Enqueue Background Video Export with WorkManager.
     * Deduplicates active ENQUEUED and EXPORTING requests for the same project/title
     * and tags jobs by projectId so deletion cancels pending exports cleanly.
     */
    fun enqueueExport(
        projectTitle: String,
        inputUriString: String,
        resolution: String = "1080p Full HD",
        framerate: String = "60fps (Smooth)",
        codec: String = "H.264 (AVC)",
        filterName: String = "Normal",
        lutAssetPath: String? = null,
        autoSaveToGallery: Boolean = true,
        projectId: String = ""
    ): String {
        val trimmedProjectId = projectId.trim()
        val jobId: String
        val uniqueWorkName: String
        synchronized(jobsLock) {
            val existingActive = findActiveDuplicateJobLocked(
                projectId = trimmedProjectId,
                projectTitle = projectTitle,
                inputUriString = inputUriString
            )
            if (existingActive != null) {
                Log.i(TAG, "Deduplicating active export job ${existingActive.id} (${existingActive.status}) for '$projectTitle'")
                return existingActive.id
            }

            jobId = UUID.randomUUID().toString()
            val workScopeKey = if (trimmedProjectId.isNotBlank()) {
                sanitizeExportFileToken(trimmedProjectId, fallback = "project")
            } else {
                sanitizeExportFileToken(projectTitle, fallback = "export")
            }
            uniqueWorkName = "StoryForge_Export_$workScopeKey"

            val jobData = ExportJobData(
                id = jobId,
                projectId = trimmedProjectId,
                projectTitle = projectTitle,
                inputUriString = inputUriString,
                resolution = resolution,
                framerate = framerate,
                codec = codec,
                filterName = filterName,
                lutAssetPath = lutAssetPath,
                autoSaveToGallery = autoSaveToGallery,
                status = ExportJobStatus.ENQUEUED,
                progress = 0,
                statusMessage = "Queued",
                timestamp = System.currentTimeMillis()
            )
            saveJobLocked(jobData)
        }

        val inputData = Data.Builder()
            .putString("JOB_ID", jobId)
            .putString("PROJECT_ID", trimmedProjectId)
            .putString("PROJECT_TITLE", projectTitle)
            .putString("INPUT_URI", inputUriString)
            .putString("RESOLUTION", resolution)
            .putString("FRAMERATE", framerate)
            .putString("CODEC", codec)
            .putString("FILTER_NAME", filterName)
            .putString("LUT_PATH", lutAssetPath ?: "")
            .putBoolean("AUTO_SAVE_GALLERY", autoSaveToGallery)
            .build()

        val constraints = Constraints.Builder()
            .setRequiresStorageNotLow(true)
            .build()

        val requestBuilder = OneTimeWorkRequestBuilder<ExportWorker>()
            .setInputData(inputData)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .addTag("$WORK_TAG_PREFIX$jobId")
            .addTag(ALL_EXPORTS_TAG)
        if (trimmedProjectId.isNotBlank()) {
            requestBuilder.addTag("$PROJECT_TAG_PREFIX$trimmedProjectId")
        }

        workManager.enqueueUniqueWork(
            uniqueWorkName,
            ExistingWorkPolicy.KEEP,
            requestBuilder.build()
        )

        return jobId
    }

    internal fun registerJobForTesting(job: ExportJobData) {
        synchronized(jobsLock) {
            saveJobLocked(job)
        }
    }

    internal fun findActiveDuplicateJob(
        projectId: String,
        projectTitle: String,
        inputUriString: String,
        nowMs: Long = System.currentTimeMillis()
    ): ExportJobData? = synchronized(jobsLock) {
        findActiveDuplicateJobLocked(projectId.trim(), projectTitle, inputUriString, nowMs)
    }

    private fun findActiveDuplicateJobLocked(
        projectId: String,
        projectTitle: String,
        inputUriString: String,
        nowMs: Long = System.currentTimeMillis()
    ): ExportJobData? {
        return getAllJobsLocked().firstOrNull { existing ->
            val isActive = existing.status == ExportJobStatus.ENQUEUED ||
                existing.status == ExportJobStatus.EXPORTING
            if (!isActive) return@firstOrNull false
            val matchesTarget = if (projectId.isNotBlank()) {
                existing.projectId == projectId
            } else {
                existing.projectTitle == projectTitle && existing.inputUriString == inputUriString
            }
            val withinActiveWindow = (nowMs - existing.timestamp) < DEDUP_WINDOW_MS ||
                existing.status == ExportJobStatus.EXPORTING
            matchesTarget && withinActiveWindow
        }
    }

    /**
     * Cancel an active or enqueued export job
     */
    fun cancelExport(jobId: String) {
        runCatching { workManager.cancelAllWorkByTag("$WORK_TAG_PREFIX$jobId") }
        updateJobStatus(jobId, ExportJobStatus.CANCELLED, statusMessage = "Cancelled by user")
    }

    /**
     * Cancels all active/enqueued export jobs associated with the given [projectId].
     * Called atomically during project deletion so background workers cannot keep writing orphaned outputs.
     */
    fun cancelJobsForProject(projectId: String): Int {
        val trimmedId = projectId.trim()
        if (trimmedId.isBlank()) return 0

        val affectedIds = mutableListOf<String>()
        synchronized(jobsLock) {
            val current = getAllJobsLocked().toMutableList()
            var changed = false
            for (i in current.indices) {
                val job = current[i]
                val isActive = job.status == ExportJobStatus.ENQUEUED ||
                    job.status == ExportJobStatus.EXPORTING
                if (job.projectId == trimmedId && isActive) {
                    current[i] = job.copy(
                        status = ExportJobStatus.CANCELLED,
                        statusMessage = "Cancelled because project was deleted"
                    )
                    affectedIds.add(job.id)
                    changed = true
                }
            }
            if (changed) {
                persistJobsLocked(current)
            }
        }

        runCatching { workManager.cancelAllWorkByTag("$PROJECT_TAG_PREFIX$trimmedId") }
        affectedIds.forEach { jobId ->
            runCatching { workManager.cancelAllWorkByTag("$WORK_TAG_PREFIX$jobId") }
        }
        return affectedIds.size
    }

    /**
     * Reconciles persisted active export jobs against WorkManager state so orphaned or crashed jobs
     * are marked accurately instead of remaining stuck forever in ENQUEUED/EXPORTING.
     */
    fun reconcileActiveJobs(
        stateLookup: (String) -> WorkInfo.State? = { jobId ->
            runCatching {
                workManager.getWorkInfosByTag("$WORK_TAG_PREFIX$jobId").get().firstOrNull()?.state
            }.getOrNull()
        }
    ): Int {
        var reconciled = 0
        synchronized(jobsLock) {
            val current = getAllJobsLocked().toMutableList()
            var changed = false
            for (i in current.indices) {
                val job = current[i]
                val isActive = job.status == ExportJobStatus.ENQUEUED ||
                    job.status == ExportJobStatus.EXPORTING
                if (!isActive) continue

                val mappedStatus = when (stateLookup(job.id)) {
                    WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> ExportJobStatus.ENQUEUED to "Queued"
                    WorkInfo.State.RUNNING -> ExportJobStatus.EXPORTING to job.statusMessage
                    WorkInfo.State.SUCCEEDED -> ExportJobStatus.COMPLETED to "Export completed"
                    WorkInfo.State.FAILED -> ExportJobStatus.FAILED to "Export worker failed"
                    WorkInfo.State.CANCELLED -> ExportJobStatus.CANCELLED to "Export cancelled"
                    null -> ExportJobStatus.FAILED to "Export job no longer scheduled (orphaned after restart)"
                }

                if (mappedStatus.first != job.status) {
                    current[i] = job.copy(
                        status = mappedStatus.first,
                        statusMessage = mappedStatus.second
                    )
                    reconciled++
                    changed = true
                }
            }
            if (changed) {
                persistJobsLocked(current)
            }
        }
        return reconciled
    }

    /**
     * Observe live progress & status for a specific export job
     */
    fun observeExportStatus(jobId: String): Flow<ExportJobData?> {
        return workManager.getWorkInfosByTagFlow("$WORK_TAG_PREFIX$jobId").map { workInfoList ->
            val workInfo = workInfoList.firstOrNull()
            synchronized(jobsLock) {
                val savedJob = getJobLocked(jobId) ?: return@synchronized null
                if (workInfo != null) {
                    val progress = workInfo.progress.getInt("PROGRESS", savedJob.progress)
                    val statusMessage = workInfo.progress.getString("STATUS_MSG")
                        ?: workInfo.outputData.getString("ERROR_MSG")
                        ?: savedJob.statusMessage
                    val outputUri = workInfo.outputData.getString("OUTPUT_URI") ?: savedJob.outputGalleryUri

                    val status = when (workInfo.state) {
                        WorkInfo.State.ENQUEUED -> ExportJobStatus.ENQUEUED
                        WorkInfo.State.RUNNING -> ExportJobStatus.EXPORTING
                        WorkInfo.State.SUCCEEDED -> ExportJobStatus.COMPLETED
                        WorkInfo.State.FAILED -> ExportJobStatus.FAILED
                        WorkInfo.State.CANCELLED -> ExportJobStatus.CANCELLED
                        WorkInfo.State.BLOCKED -> ExportJobStatus.ENQUEUED
                    }

                    val updatedJob = savedJob.copy(
                        progress = progress,
                        status = status,
                        statusMessage = statusMessage,
                        outputGalleryUri = outputUri
                    )
                    saveJobLocked(updatedJob)
                    updatedJob
                } else {
                    savedJob
                }
            }
        }
    }

    fun getAllJobs(): List<ExportJobData> = synchronized(jobsLock) {
        getAllJobsLocked()
    }

    private fun getAllJobsLocked(): List<ExportJobData> {
        val json = prefs.getString(KEY_ACTIVE_JOBS, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<ExportJobData>>() {}.type
            gson.fromJson(json, type) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun getJobLocked(jobId: String): ExportJobData? {
        return getAllJobsLocked().find { it.id == jobId }
    }

    private fun saveJobLocked(job: ExportJobData) {
        val list = getAllJobsLocked().toMutableList()
        val index = list.indexOfFirst { it.id == job.id }
        if (index >= 0) {
            list[index] = job
        } else {
            list.add(0, job)
        }
        persistJobsLocked(list)
    }

    private fun persistJobsLocked(list: List<ExportJobData>) {
        prefs.edit().putString(KEY_ACTIVE_JOBS, gson.toJson(list)).apply()
    }

    internal fun updateJobStatus(
        jobId: String,
        status: ExportJobStatus,
        progress: Int? = null,
        statusMessage: String? = null,
        outputGalleryUri: String? = null
    ) {
        synchronized(jobsLock) {
            val job = getJobLocked(jobId) ?: return
            saveJobLocked(
                job.copy(
                    status = status,
                    progress = progress ?: job.progress,
                    statusMessage = statusMessage ?: job.statusMessage,
                    outputGalleryUri = outputGalleryUri ?: job.outputGalleryUri
                )
            )
        }
    }

    private fun cleanupCompletedJobs() {
        synchronized(jobsLock) {
            val now = System.currentTimeMillis()
            val list = getAllJobsLocked().filter {
                val age = now - it.timestamp
                age < 7L * 24L * 60L * 60L * 1000L
            }
            persistJobsLocked(list)
        }
    }
}

/**
 * WorkManager Background CoroutineWorker for rendering & exporting
 */
class ExportWorker(
    private val appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val notificationId = NOTIFICATION_BASE_ID + id.hashCode() % 1000

    companion object {
        const val NOTIFICATION_BASE_ID = 4000
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val jobId = inputData.getString("JOB_ID") ?: return@withContext Result.failure()
        val projectTitle = inputData.getString("PROJECT_TITLE") ?: "StoryForge_Export"
        val inputUriStr = inputData.getString("INPUT_URI") ?: ""
        val autoSaveGallery = inputData.getBoolean("AUTO_SAVE_GALLERY", true)
        val exportMaster = runCatching { ExportMaster.getInstance(appContext) }.getOrNull()

        val tempOutputDir = File(appContext.cacheDir, "exports").apply { mkdirs() }
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeTitle = sanitizeExportFileToken(projectTitle, fallback = "StoryForge_Export")
        val uniqueSuffix = UUID.randomUUID().toString().take(8)
        val tempFile = File(tempOutputDir, "TEMP_${safeTitle}_${timeStamp}_$uniqueSuffix.mp4")
        var keepTempFileOnSuccess = false

        try {
            // Read temperature honestly; null means unavailable and must not trigger throttling.
            val deviceTemp = DeviceThermalEngine.getDeviceTemperature(appContext)
            if (deviceTemp != null) {
                Log.d(ExportMaster.TAG, "ExportWorker measured device temperature: ${deviceTemp}°C")
            } else {
                Log.d(ExportMaster.TAG, "ExportWorker device temperature unavailable (unknown)")
            }

            if (isStopped) {
                exportMaster?.updateJobStatus(jobId, ExportJobStatus.CANCELLED, statusMessage = "Cancelled")
                showCancelNotification(projectTitle)
                return@withContext Result.failure()
            }

            exportMaster?.updateJobStatus(jobId, ExportJobStatus.EXPORTING, progress = 10, statusMessage = "Raw source copy (unrendered)...")
            setForeground(createForegroundInfo(projectTitle, 5, "Validating source video..."))
            setProgress(
                Data.Builder()
                    .putInt("PROGRESS", 10)
                    .putString("STATUS_MSG", "Raw source copy (edits require editor export)...")
                    .build()
            )

            // Copy real source bytes with storage check and no sample-video substitution
            writeExportOutputFile(appContext, inputUriStr, tempFile)

            if (isStopped) {
                showCancelNotification(projectTitle)
                return@withContext Result.failure()
            }

            if (!tempFile.exists() || tempFile.length() <= 0L) {
                throw GalleryExportException(
                    GalleryExportError.SOURCE_UNREADABLE,
                    "Copied video file was not generated properly on disk."
                )
            }

            // Auto Save to Gallery via MediaStore with VideoAssetValidator & full verification
            val galleryUri: Uri = if (autoSaveGallery) {
                setProgress(
                    Data.Builder()
                        .putInt("PROGRESS", 65)
                        .putString("STATUS_MSG", "Validating video & saving to Gallery...")
                        .build()
                )
                setForeground(createForegroundInfo(projectTitle, 65, "Validating & saving to Gallery..."))

                val result = saveVideoToMediaStore(appContext, tempFile, projectTitle)
                if (result.isSuccess) {
                    result.getOrThrow()
                } else {
                    throw result.exceptionOrNull()
                        ?: GalleryExportException(
                            GalleryExportError.INTERNAL_ERROR,
                            "MediaStore save failed."
                        )
                }
            } else {
                setProgress(
                    Data.Builder()
                        .putInt("PROGRESS", 65)
                        .putString("STATUS_MSG", "Validating video file...")
                        .build()
                )
                val validation = VideoAssetValidator.validateVideoFile(tempFile, autoDeleteIfCorrupt = false)
                if (!validation.isValid) {
                    throw GalleryExportException(
                        GalleryExportError.INVALID_VIDEO_ASSET,
                        validation.errorMessage ?: "Video asset validation failed."
                    )
                }
                keepTempFileOnSuccess = true
                Uri.fromFile(tempFile)
            }

            setProgress(
                Data.Builder()
                    .putInt("PROGRESS", 100)
                    .putString("STATUS_MSG", "Video saved successfully!")
                    .build()
            )

            exportMaster?.updateJobStatus(
                jobId = jobId,
                status = ExportJobStatus.COMPLETED,
                progress = 100,
                statusMessage = "Source video saved (unrendered copy)",
                outputGalleryUri = galleryUri.toString()
            )
            showCompletedNotification(projectTitle, galleryUri)

            Result.success(
                Data.Builder()
                    .putString("OUTPUT_URI", galleryUri.toString())
                    .putInt("PROGRESS", 100)
                    .putString("JOB_ID", jobId)
                    .build()
            )
        } catch (e: CancellationException) {
            exportMaster?.updateJobStatus(jobId, ExportJobStatus.CANCELLED, statusMessage = "Export cancelled")
            showCancelNotification(projectTitle)
            throw e
        } catch (e: Exception) {
            Log.e(ExportMaster.TAG, "ExportWorker failed for $projectTitle", e)
            val errMsg = e.localizedMessage ?: "Export failed"
            val errCode = (e as? GalleryExportException)?.errorCode?.name
                ?: GalleryExportError.INTERNAL_ERROR.name
            exportMaster?.updateJobStatus(jobId, ExportJobStatus.FAILED, statusMessage = errMsg)
            showErrorNotification(projectTitle, errMsg)
            Result.failure(
                Data.Builder()
                    .putString("ERROR_MSG", errMsg)
                    .putString("ERROR_CODE", errCode)
                    .build()
            )
        } finally {
            if (!keepTempFileOnSuccess) {
                safeDeleteTempFile(tempFile)
            }
        }
    }

    private fun createForegroundInfo(title: String, progress: Int, statusMsg: String): ForegroundInfo {
        val cancelIntent = WorkManager.getInstance(appContext).createCancelPendingIntent(id)

        val openAppIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            appContext,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, ExportMaster.NOTIFICATION_CHANNEL_ID)
            .setContentTitle("🎬 Exporting: $title")
            .setContentText("$statusMsg ($progress%)")
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setProgress(100, progress, false)
            .setOngoing(true)
            .setContentIntent(contentPendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private fun showCompletedNotification(title: String, videoUri: Uri?) {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(videoUri, "video/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            notificationId + 1,
            viewIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, ExportMaster.NOTIFICATION_CHANNEL_ID)
            .setContentTitle("✅ Export Complete!")
            .setContentText("$title has been saved to Movies/StoryForge/ in your Gallery.")
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        notificationManager.notify(notificationId, notification)
    }

    private fun showCancelNotification(title: String) {
        val notification = NotificationCompat.Builder(appContext, ExportMaster.NOTIFICATION_CHANNEL_ID)
            .setContentTitle("Export Cancelled")
            .setContentText("Export for $title was cancelled.")
            .setSmallIcon(android.R.drawable.ic_menu_close_clear_cancel)
            .setAutoCancel(true)
            .build()
        notificationManager.notify(notificationId, notification)
    }

    private fun showErrorNotification(title: String, error: String) {
        val notification = NotificationCompat.Builder(appContext, ExportMaster.NOTIFICATION_CHANNEL_ID)
            .setContentTitle("❌ Export Failed")
            .setContentText("Failed to export $title: $error")
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setAutoCancel(true)
            .build()
        notificationManager.notify(notificationId, notification)
    }
}

/**
 * Safely copies bytes from a valid local file or content URI into [destinationFile].
 * Never substitutes demo/sample video media. Throws [GalleryExportException] on failure.
 */
fun writeExportOutputFile(context: Context, inputUriStr: String, destinationFile: File) {
    writeExportOutputFileInternal(
        context = context,
        inputUriStr = inputUriStr,
        destinationFile = destinationFile
    )
}

internal fun writeExportOutputFileInternal(
    context: Context,
    inputUriStr: String,
    destinationFile: File,
    contentResolverOverride: ContentResolver? = null,
    availableBytesProvider: (File) -> Long? = ::queryUsableBytes
) {
    safeDeleteTempFile(destinationFile)

    if (inputUriStr.isBlank()) {
        throw GalleryExportException(
            GalleryExportError.MISSING_SOURCE_URI,
            "Source video URI is missing or blank."
        )
    }

    val resolver = contentResolverOverride ?: context.contentResolver
    val uri = Uri.parse(inputUriStr)
    val scheme = uri.scheme?.lowercase(Locale.US)
    val parentDir = destinationFile.parentFile ?: context.cacheDir
    if (!parentDir.exists()) {
        parentDir.mkdirs()
    }

    try {
        when (scheme) {
            "file", null -> {
                val sourcePath = if (scheme == "file") uri.path else inputUriStr
                if (sourcePath.isNullOrBlank()) {
                    throw GalleryExportException(
                        GalleryExportError.MISSING_SOURCE_URI,
                        "Source file path is empty."
                    )
                }
                val sourceFile = File(sourcePath)
                if (!sourceFile.exists() || !sourceFile.isFile) {
                    throw GalleryExportException(
                        GalleryExportError.SOURCE_UNREADABLE,
                        "Source video file does not exist or is not a file: ${sourceFile.name}"
                    )
                }
                val expectedBytes = sourceFile.length()
                if (expectedBytes <= 0L) {
                    throw GalleryExportException(
                        GalleryExportError.SOURCE_UNREADABLE,
                        "Source video file is empty (0 bytes): ${sourceFile.name}"
                    )
                }

                ensureSufficientStorage(parentDir, expectedBytes, availableBytesProvider)

                val copiedBytes = FileInputStream(sourceFile).use { input ->
                    copyStreamWithSync(input, destinationFile)
                }
                verifyCopiedBytes(copiedBytes, expectedBytes)
            }

            "content" -> {
                val expectedBytes = queryContentUriSize(resolver, uri)
                if (expectedBytes != null && expectedBytes == 0L) {
                    throw GalleryExportException(
                        GalleryExportError.SOURCE_UNREADABLE,
                        "Source content URI is empty (0 bytes)."
                    )
                }

                ensureSufficientStorage(parentDir, expectedBytes ?: 0L, availableBytesProvider)

                val inputStream = resolver.openInputStream(uri)
                    ?: throw GalleryExportException(
                        GalleryExportError.SOURCE_UNREADABLE,
                        "Cannot open source video stream for URI: $uri"
                    )
                val copiedBytes = inputStream.use { input ->
                    copyStreamWithSync(input, destinationFile)
                }
                verifyCopiedBytes(copiedBytes, expectedBytes)
            }

            else -> {
                throw GalleryExportException(
                    GalleryExportError.SOURCE_UNREADABLE,
                    "Unsupported source URI scheme '$scheme'. Only local file and content URIs are supported."
                )
            }
        }
    } catch (e: GalleryExportException) {
        safeDeleteTempFile(destinationFile)
        throw e
    } catch (e: Exception) {
        safeDeleteTempFile(destinationFile)
        throw GalleryExportException(
            GalleryExportError.SOURCE_UNREADABLE,
            "Failed to read source video: ${e.localizedMessage ?: e.javaClass.simpleName}",
            e
        )
    }
}

private fun copyStreamWithSync(input: java.io.InputStream, destinationFile: File): Long {
    var totalCopied = 0L
    val buffer = ByteArray(COPY_BUFFER_SIZE_BYTES)
    FileOutputStream(destinationFile).use { out ->
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read > 0) {
                out.write(buffer, 0, read)
                totalCopied += read
            }
        }
        out.flush()
        try {
            out.fd.sync()
        } catch (e: Exception) {
            Log.w(ExportMaster.TAG, "Temp file fsync warning: ${e.message}")
        }
    }
    return totalCopied
}

private fun verifyCopiedBytes(copiedBytes: Long, expectedBytes: Long?) {
    if (copiedBytes <= 0L) {
        throw GalleryExportException(
            GalleryExportError.SOURCE_UNREADABLE,
            "Copied 0 bytes from source video."
        )
    }
    if (expectedBytes != null && expectedBytes > 0L && copiedBytes != expectedBytes) {
        throw GalleryExportException(
            GalleryExportError.BYTE_COUNT_MISMATCH,
            "Source copy byte mismatch: copied $copiedBytes bytes, expected $expectedBytes bytes."
        )
    }
}

private fun ensureSufficientStorage(
    directory: File,
    requiredContentBytes: Long,
    availableBytesProvider: (File) -> Long?
) {
    val usableBytes = availableBytesProvider(directory) ?: return
    val requiredTotal = requiredContentBytes + STORAGE_SAFETY_BUFFER_BYTES
    if (usableBytes < requiredTotal) {
        throw GalleryExportException(
            GalleryExportError.INSUFFICIENT_STORAGE,
            "Insufficient storage space: need at least ${requiredTotal / (1024 * 1024)} MB free."
        )
    }
}

internal fun queryUsableBytes(directory: File): Long? {
    return try {
        val usable = directory.usableSpace
        if (usable > 0L) usable else null
    } catch (_: Exception) {
        null
    }
}

private fun queryContentUriSize(resolver: ContentResolver, uri: Uri): Long? {
    return try {
        resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && !cursor.isNull(idx)) {
                    val size = cursor.getLong(idx)
                    if (size >= 0L) size else null
                } else null
            } else null
        }
    } catch (_: Exception) {
        null
    }
}

internal fun safeDeleteTempFile(file: File) {
    try {
        if (file.exists() && !file.delete()) {
            Log.w(ExportMaster.TAG, "Could not delete temp file: ${file.absolutePath}")
        }
    } catch (e: Exception) {
        Log.w(ExportMaster.TAG, "Exception deleting temp file: ${file.absolutePath}", e)
    }
}

private fun safeDeleteMediaStoreRow(resolver: ContentResolver, contentUri: Uri) {
    try {
        resolver.delete(contentUri, null, null)
    } catch (e: Exception) {
        Log.w(ExportMaster.TAG, "Failed to clean up pending MediaStore row: $contentUri", e)
    }
}

/**
 * Verified MediaStore Gallery Save Flow:
 * 1. Verify source file exists and length > 0
 * 2. Verify API-level storage permission (API 24–28 only)
 * 3. Run VideoAssetValidator.validateVideoFile() before MediaStore insert
 * 4. Sanitize filename and build ContentValues (IS_PENDING=1 on API 29+)
 * 5. Insert into MediaStore.Video.Media.EXTERNAL_CONTENT_URI
 * 6. Write exact MP4 bytes via ParcelFileDescriptor & sync, verify exact byte count
 * 7. Verify readable ContentResolver stream and video MIME type
 * 8. Finalize IS_PENDING=0 (API 29+) and verify row metadata; delete pending row on any failure
 */
fun saveVideoToMediaStore(context: Context, sourceFile: File, projectTitle: String): Result<Uri> {
    return saveVideoToMediaStoreInternal(
        context = context,
        sourceFile = sourceFile,
        projectTitle = projectTitle
    )
}

internal fun saveVideoToMediaStoreInternal(
    context: Context,
    sourceFile: File,
    projectTitle: String,
    sdkInt: Int = Build.VERSION.SDK_INT,
    contentResolverOverride: ContentResolver? = null,
    storagePermissionCheck: (Context, Int) -> Boolean = ::hasLegacyGalleryWritePermission,
    assetValidator: (File) -> VideoAssetValidator.ValidationResult = { file ->
        VideoAssetValidator.validateVideoFile(file, autoDeleteIfCorrupt = false)
    },
    displayNameOverride: String? = null
): Result<Uri> {
    val tag = ExportMaster.TAG
    val resolver = contentResolverOverride ?: context.contentResolver

    // Step 1: Verify output file exists and size > 0
    if (!sourceFile.exists() || !sourceFile.isFile) {
        val err = "Source video file does not exist at ${sourceFile.absolutePath}"
        Log.e(tag, "[Step 1/8] $err")
        return Result.failure(GalleryExportException(GalleryExportError.SOURCE_UNREADABLE, err))
    }
    val sourceLength = sourceFile.length()
    if (sourceLength <= 0L) {
        val err = "Source video file is empty (0 bytes) at ${sourceFile.absolutePath}"
        Log.e(tag, "[Step 1/8] $err")
        return Result.failure(GalleryExportException(GalleryExportError.SOURCE_UNREADABLE, err))
    }

    // Step 2: Check API-level storage permission (legacy API 24–28 only)
    if (!storagePermissionCheck(context, sdkInt)) {
        val err = "Storage permission is required to save videos to Gallery on Android 9 and below."
        Log.e(tag, "[Step 2/8] $err")
        return Result.failure(GalleryExportException(GalleryExportError.STORAGE_PERMISSION_REQUIRED, err))
    }

    // Step 3: Validate actual video container & playable video track BEFORE MediaStore insert
    val validation = try {
        assetValidator(sourceFile)
    } catch (e: Exception) {
        VideoAssetValidator.ValidationResult(
            isValid = false,
            errorMessage = "Video validation error: ${e.localizedMessage ?: e.javaClass.simpleName}"
        )
    }
    if (!validation.isValid) {
        val err = validation.errorMessage ?: "Video failed container validation before Gallery save."
        Log.e(tag, "[Step 3/8] $err")
        return Result.failure(GalleryExportException(GalleryExportError.INVALID_VIDEO_ASSET, err))
    }

    val cleanTitle = sanitizeExportFileToken(projectTitle, fallback = "StoryForge_Video")
    val timeStamp = SimpleDateFormat("yyyy_MM_dd_HHmmss", Locale.US).format(Date())
    val fileName = displayNameOverride?.takeIf { it.isNotBlank() }
        ?: "StoryForge_${cleanTitle}_$timeStamp.mp4"
    val relativePath = GALLERY_RELATIVE_PATH

    // Step 4: Build ContentValues
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.TITLE, cleanTitle)
        put(MediaStore.Video.Media.DATE_ADDED, System.currentTimeMillis() / 1000)
        put(MediaStore.Video.Media.DATE_MODIFIED, System.currentTimeMillis() / 1000)
        put(MediaStore.Video.Media.DATE_TAKEN, System.currentTimeMillis())

        if (sdkInt >= Build.VERSION_CODES.Q) {
            put(MediaStore.Video.Media.RELATIVE_PATH, relativePath)
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
    }

    // Step 5: Insert into MediaStore and verify non-null content Uri
    val collectionUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val contentUri = try {
        resolver.insert(collectionUri, values)
    } catch (e: Exception) {
        Log.e(tag, "[Step 5/8] Exception during MediaStore.insert", e)
        return Result.failure(
            GalleryExportException(
                GalleryExportError.MEDIASTORE_INSERT_FAILED,
                "Failed to create Gallery entry: ${e.localizedMessage ?: e.javaClass.simpleName}",
                e
            )
        )
    }

    if (contentUri == null) {
        val err = "MediaStore.insert returned null content Uri. Verify storage availability and permissions."
        Log.e(tag, "[Step 5/8] $err")
        return Result.failure(GalleryExportException(GalleryExportError.MEDIASTORE_INSERT_FAILED, err))
    }

    // Step 6: Write MP4 bytes to returned content:// Uri, sync FD, verify exact byte count
    var bytesCopied = 0L
    try {
        val pfd = resolver.openFileDescriptor(contentUri, "w")
            ?: throw GalleryExportException(
                GalleryExportError.MEDIASTORE_WRITE_FAILED,
                "Cannot open output file descriptor for MediaStore Uri: $contentUri"
            )

        pfd.use { parcelFd ->
            val fd = parcelFd.fileDescriptor
            FileOutputStream(fd).use { outStream ->
                FileInputStream(sourceFile).use { inStream ->
                    bytesCopied = inStream.copyTo(outStream, bufferSize = COPY_BUFFER_SIZE_BYTES)
                }
                outStream.flush()
                try {
                    fd.sync()
                } catch (e: Exception) {
                    Log.w(tag, "File descriptor sync note: ${e.message}")
                }
            }
        }
    } catch (e: GalleryExportException) {
        Log.e(tag, "[Step 6/8] ${e.message}", e)
        safeDeleteMediaStoreRow(resolver, contentUri)
        return Result.failure(e)
    } catch (e: Exception) {
        Log.e(tag, "[Step 6/8] Failed to write bytes to MediaStore Uri: $contentUri", e)
        safeDeleteMediaStoreRow(resolver, contentUri)
        return Result.failure(
            GalleryExportException(
                GalleryExportError.MEDIASTORE_WRITE_FAILED,
                "Failed writing video bytes to Gallery: ${e.localizedMessage ?: e.javaClass.simpleName}",
                e
            )
        )
    }

    if (bytesCopied <= 0L || bytesCopied != sourceLength) {
        safeDeleteMediaStoreRow(resolver, contentUri)
        val err = "Gallery write byte mismatch: wrote $bytesCopied bytes, expected $sourceLength bytes."
        Log.e(tag, "[Step 6/8] $err")
        return Result.failure(GalleryExportException(GalleryExportError.BYTE_COUNT_MISMATCH, err))
    }

    // Step 7: Verify ContentResolver stream readability and MIME type
    try {
        val stream = resolver.openInputStream(contentUri)
            ?: throw GalleryExportException(
                GalleryExportError.MEDIASTORE_VERIFICATION_FAILED,
                "Cannot open saved MediaStore stream for verification: $contentUri"
            )
        val canRead = stream.use { testIn ->
            val buf = ByteArray(1024)
            testIn.read(buf) > 0
        }
        if (!canRead) {
            throw GalleryExportException(
                GalleryExportError.MEDIASTORE_VERIFICATION_FAILED,
                "Saved MediaStore video stream returned no readable bytes."
            )
        }

        val mimeType = resolver.getType(contentUri)
        if (mimeType != null && !mimeType.startsWith("video/")) {
            throw GalleryExportException(
                GalleryExportError.MEDIASTORE_VERIFICATION_FAILED,
                "Unexpected Gallery MIME type '$mimeType' (expected video/*)."
            )
        }
    } catch (e: GalleryExportException) {
        safeDeleteMediaStoreRow(resolver, contentUri)
        return Result.failure(e)
    } catch (e: Exception) {
        safeDeleteMediaStoreRow(resolver, contentUri)
        return Result.failure(
            GalleryExportException(
                GalleryExportError.MEDIASTORE_VERIFICATION_FAILED,
                "Gallery stream verification failed: ${e.localizedMessage ?: e.javaClass.simpleName}",
                e
            )
        )
    }

    // Step 8: Finalize IS_PENDING = 0 (API 29+) and verify row metadata
    if (sdkInt >= Build.VERSION_CODES.Q) {
        val updateValues = ContentValues().apply {
            put(MediaStore.Video.Media.IS_PENDING, 0)
        }
        val rowsUpdated = try {
            resolver.update(contentUri, updateValues, null, null)
        } catch (e: Exception) {
            safeDeleteMediaStoreRow(resolver, contentUri)
            return Result.failure(
                GalleryExportException(
                    GalleryExportError.MEDIASTORE_FINALIZE_FAILED,
                    "Failed finalizing Gallery entry (IS_PENDING): ${e.localizedMessage ?: e.javaClass.simpleName}",
                    e
                )
            )
        }
        if (rowsUpdated <= 0) {
            safeDeleteMediaStoreRow(resolver, contentUri)
            return Result.failure(
                GalleryExportException(
                    GalleryExportError.MEDIASTORE_FINALIZE_FAILED,
                    "Failed finalizing Gallery entry: IS_PENDING update modified 0 rows."
                )
            )
        }
    }

    var verifiedSize = -1L
    var verifiedDisplayName: String? = null
    try {
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.SIZE
        )
        resolver.query(contentUri, projection, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) {
                safeDeleteMediaStoreRow(resolver, contentUri)
                return Result.failure(
                    GalleryExportException(
                        GalleryExportError.MEDIASTORE_VERIFICATION_FAILED,
                        "Finalized MediaStore entry could not be queried back from Gallery."
                    )
                )
            }
            val sizeIdx = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
            val nameIdx = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) verifiedSize = cursor.getLong(sizeIdx)
            if (nameIdx >= 0 && !cursor.isNull(nameIdx)) verifiedDisplayName = cursor.getString(nameIdx)
        }
    } catch (e: Exception) {
        Log.w(tag, "[Step 8/8] MediaStore query verification warning: ${e.message}")
    }

    if (verifiedSize > 0L && verifiedSize != sourceLength) {
        safeDeleteMediaStoreRow(resolver, contentUri)
        val err = "Finalized MediaStore SIZE mismatch: row reports $verifiedSize bytes, expected $sourceLength bytes."
        Log.e(tag, "[Step 8/8] $err")
        return Result.failure(GalleryExportException(GalleryExportError.BYTE_COUNT_MISMATCH, err))
    }

    Log.i(
        tag,
        "[Step 8/8] GALLERY SAVE VERIFIED: contentUri=$contentUri | verifiedSize=$verifiedSize bytes | written=$bytesCopied bytes | name=$verifiedDisplayName"
    )
    return Result.success(contentUri)
}

/**
 * Helper to register Notification Channel
 */
fun createNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            ExportMaster.NOTIFICATION_CHANNEL_ID,
            ExportMaster.NOTIFICATION_CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows real-time progress for background video rendering and exports"
            enableVibration(false)
            setShowBadge(false)
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }
}

/**
 * Data models for Export Job Tracking
 */
data class ExportJobData(
    val id: String,
    val projectTitle: String,
    val inputUriString: String,
    val resolution: String,
    val framerate: String,
    val codec: String = "H.264 (AVC)",
    val filterName: String,
    val lutAssetPath: String? = null,
    val autoSaveToGallery: Boolean = true,
    val status: ExportJobStatus = ExportJobStatus.ENQUEUED,
    val progress: Int = 0,
    val statusMessage: String = "Queued",
    val outputGalleryUri: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val projectId: String = ""
)

enum class ExportJobStatus {
    ENQUEUED,
    EXPORTING,
    COMPLETED,
    FAILED,
    CANCELLED
}
