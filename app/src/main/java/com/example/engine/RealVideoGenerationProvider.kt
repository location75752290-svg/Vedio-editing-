package com.example.engine

import android.content.Context
import android.util.Log
import com.example.domain.SecretManager
import com.example.domain.model.CameraDirectionType
import com.example.domain.model.GenerationJobStatus
import com.example.domain.model.JobStatus
import com.example.domain.model.ProviderCapabilityMatrix
import com.example.domain.model.ProviderCapabilityProfile
import com.example.domain.model.TtvAspectRatio
import com.example.domain.model.VideoGenerationRequest
import com.example.domain.model.VideoVisualStyle
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Typed provider exception carrying explicit retryability so WorkManager distinguishes
 * transient network/429/5xx failures from permanent 4xx/configuration/validation errors.
 */
class VideoProviderException(
    message: String,
    val errorCode: String,
    val httpCode: Int? = null,
    val isRetryable: Boolean = false,
    cause: Throwable? = null
) : IOException(message, cause)

sealed class RemoteOperationPollResult {
    data object Processing : RemoteOperationPollResult()
    data class Completed(val videoUri: String) : RemoteOperationPollResult()
    data class Failed(
        val errorCode: String,
        val errorMessage: String,
        val isRetryable: Boolean
    ) : RemoteOperationPollResult()
    data object Cancelled : RemoteOperationPollResult()
    data class TransientError(val errorMessage: String, val errorCode: String = "POLL_TRANSIENT_ERROR") : RemoteOperationPollResult()
}

/**
 * RealVideoGenerationProvider:
 * Production video generation provider implementing asynchronous generation,
 * job status polling, secure secret handling, health checks, and download validation.
 *
 * Crash-window / idempotency note:
 * The Gemini `veo-2.0-generate-001:predictLongRunning` REST endpoint does not document a
 * client-supplied idempotency key header, so this provider intentionally does NOT invent one.
 * Callers must persist submission phase (`SUBMISSION_IN_FLIGHT`) before calling
 * `submitLongRunningOperation` and persist the returned `operationName` immediately afterward.
 */
open class RealVideoGenerationProvider(
    private val context: Context,
    httpClientOverride: OkHttpClient? = null,
    private val baseUrlOverride: String? = null,
    private val apiKeyProviderOverride: (() -> String?)? = null
) : VideoGenerationProvider {

    override val providerName: String = "Google Veo 2 / 3.1 Cloud API"
    override val providerId: String = "google_veo"
    override var errorDetails: String? = null

    private val httpClient: OkHttpClient = httpClientOverride ?: OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val baseUrl: String
        get() = (baseUrlOverride ?: "https://generativelanguage.googleapis.com/v1beta").trimEnd('/')

    private val gson = Gson()

    // Thread-safe in-memory status tracking for legacy callers within the same process session
    private val activeJobs = ConcurrentHashMap<String, GenerationJobStatus>()
    private val jobRequests = ConcurrentHashMap<String, VideoGenerationRequest>()

    private fun resolveApiKey(): String? = apiKeyProviderOverride?.invoke() ?: SecretManager.getVideoApiKey(context)

    override fun isConfigured(): Boolean {
        val apiKey = resolveApiKey()
        return !apiKey.isNullOrBlank()
    }

    override fun isAvailable(): Boolean {
        return isConfigured() && errorDetails == null
    }

    override fun getStatus(): ProviderStatus {
        return when {
            !isConfigured() -> ProviderStatus.API_KEY_REQUIRED
            errorDetails != null -> ProviderStatus.ERROR
            else -> ProviderStatus.AVAILABLE
        }
    }

    override fun capabilities(): ProviderCapabilityProfile {
        return ProviderCapabilityMatrix.getProfile(providerId)
    }

    override suspend fun checkHealth(): ProviderHealthStatus {
        return performHealthCheck().status
    }

    override suspend fun performHealthCheck(): ProviderHealthCheckResult = withContext(Dispatchers.IO) {
        val apiKey = SecretManager.getVideoApiKey(context)
        if (apiKey.isNullOrBlank()) {
            return@withContext ProviderHealthCheckResult(
                category = "VIDEO AI",
                providerName = providerName,
                model = "veo-2.0-generate-001",
                status = ProviderHealthStatus.NOT_CONFIGURED,
                latencyMs = null,
                lastCheckedTimestamp = System.currentTimeMillis(),
                errorMessage = "API Key not configured in Secrets",
                capabilities = capabilities()
            )
        }

        val startTime = System.currentTimeMillis()
        try {
            val probeUrl = "https://generativelanguage.googleapis.com/v1beta/models"
            val request = Request.Builder()
                .url(probeUrl)
                .header("x-goog-api-key", apiKey)
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - startTime
                when (response.code) {
                    200 -> ProviderHealthCheckResult(
                        category = "VIDEO AI",
                        providerName = providerName,
                        model = "veo-2.0-generate-001",
                        status = ProviderHealthStatus.CONNECTED,
                        latencyMs = latency,
                        lastCheckedTimestamp = System.currentTimeMillis(),
                        capabilities = capabilities()
                    )
                    401, 403 -> ProviderHealthCheckResult(
                        category = "VIDEO AI",
                        providerName = providerName,
                        model = "veo-2.0-generate-001",
                        status = ProviderHealthStatus.AUTHENTICATION_ERROR,
                        latencyMs = latency,
                        lastCheckedTimestamp = System.currentTimeMillis(),
                        errorMessage = "Authentication failed (HTTP ${response.code})",
                        capabilities = capabilities()
                    )
                    429 -> ProviderHealthCheckResult(
                        category = "VIDEO AI",
                        providerName = providerName,
                        model = "veo-2.0-generate-001",
                        status = ProviderHealthStatus.QUOTA_ERROR,
                        latencyMs = latency,
                        lastCheckedTimestamp = System.currentTimeMillis(),
                        errorMessage = "Rate limit or quota exceeded (HTTP 429)",
                        capabilities = capabilities()
                    )
                    in 500..599 -> ProviderHealthCheckResult(
                        category = "VIDEO AI",
                        providerName = providerName,
                        model = "veo-2.0-generate-001",
                        status = ProviderHealthStatus.UNAVAILABLE,
                        latencyMs = latency,
                        lastCheckedTimestamp = System.currentTimeMillis(),
                        errorMessage = "Service unavailable (HTTP ${response.code})",
                        capabilities = capabilities()
                    )
                    else -> ProviderHealthCheckResult(
                        category = "VIDEO AI",
                        providerName = providerName,
                        model = "veo-2.0-generate-001",
                        status = ProviderHealthStatus.UNAVAILABLE,
                        latencyMs = latency,
                        lastCheckedTimestamp = System.currentTimeMillis(),
                        errorMessage = "Unexpected response (HTTP ${response.code})",
                        capabilities = capabilities()
                    )
                }
            }
        } catch (e: IOException) {
            val latency = System.currentTimeMillis() - startTime
            ProviderHealthCheckResult(
                category = "VIDEO AI",
                providerName = providerName,
                model = "veo-2.0-generate-001",
                status = ProviderHealthStatus.NETWORK_ERROR,
                latencyMs = latency,
                lastCheckedTimestamp = System.currentTimeMillis(),
                errorMessage = "Network failure: ${SecretManager.redactSensitive(e.localizedMessage, apiKey)}",
                capabilities = capabilities()
            )
        } catch (e: Exception) {
            ProviderHealthCheckResult(
                category = "VIDEO AI",
                providerName = providerName,
                model = "veo-2.0-generate-001",
                status = ProviderHealthStatus.UNAVAILABLE,
                latencyMs = null,
                lastCheckedTimestamp = System.currentTimeMillis(),
                errorMessage = SecretManager.redactSensitive(e.localizedMessage, apiKey).ifBlank { "Health check failed" },
                capabilities = capabilities()
            )
        }
    }

    private fun classifyHttpError(code: Int, contextLabel: String): VideoProviderException {
        val isRetryable = code == 408 || code == 429 || code in 500..599
        val errorCode = when (code) {
            401, 403 -> "HTTP_AUTH_$code"
            404 -> "HTTP_NOT_FOUND"
            429 -> "HTTP_RATE_LIMIT"
            in 500..599 -> "HTTP_SERVER_$code"
            else -> "HTTP_$code"
        }
        return VideoProviderException(
            message = "$contextLabel failed (HTTP $code)",
            errorCode = errorCode,
            httpCode = code,
            isRetryable = isRetryable
        )
    }

    /**
     * Submits a long-running generation request directly to the provider and returns the real
     * server-assigned operation name. Never fabricates an operation ID if omitted by the server.
     *
     * Note: The Gemini `predictLongRunning` REST endpoint does not document a client-supplied
     * idempotency key header, so [idempotencyKey] is used for local tracking/audit only.
     */
    open suspend fun submitLongRunningOperation(
        request: VideoGenerationRequest,
        idempotencyKey: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey()
        if (apiKey.isNullOrBlank()) {
            val err = "Video AI Provider Not Configured. Please configure API keys securely."
            errorDetails = err
            return@withContext Result.failure(
                VideoProviderException(err, errorCode = "PROVIDER_NOT_CONFIGURED", isRetryable = false)
            )
        }

        try {
            val endpoint = "$baseUrl/models/veo-2.0-generate-001:predictLongRunning"
            val payload = """
                {
                    "instances": [
                        {
                            "prompt": ${gson.toJson(request.prompt)},
                            "aspect_ratio": ${gson.toJson(request.aspectRatio)},
                            "duration_seconds": ${request.duration.toInt().coerceIn(3, 10)}
                        }
                    ],
                    "parameters": {
                        "sampleCount": 1
                    }
                }
            """.trimIndent()

            val httpReq = Request.Builder()
                .url(endpoint)
                .header("x-goog-api-key", apiKey)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(httpReq).execute().use { resp ->
                val bodyStr = resp.body?.string() ?: ""
                if (!resp.isSuccessful) {
                    val classified = classifyHttpError(resp.code, "Provider request")
                    Log.e(TAG, classified.message ?: "Provider request failed")
                    return@withContext Result.failure(classified)
                }

                val json = runCatching { gson.fromJson(bodyStr, JsonObject::class.java) }.getOrNull()
                val operationName = json?.get("name")?.asString?.trim()
                if (operationName.isNullOrBlank()) {
                    return@withContext Result.failure(
                        VideoProviderException(
                            message = "Provider response omitted a valid operation name.",
                            errorCode = "INVALID_PROVIDER_RESPONSE",
                            isRetryable = false
                        )
                    )
                }

                Log.i(TAG, "Submitted video generation operation: $operationName (localKey=${idempotencyKey?.take(8) ?: "none"})")
                Result.success(operationName)
            }
        } catch (e: VideoProviderException) {
            Result.failure(e)
        } catch (e: IOException) {
            val safeMsg = SecretManager.redactSensitive(e.localizedMessage, apiKey).ifBlank { "Network submission error" }
            Log.e(TAG, "Video generation network submission error: $safeMsg (${e::class.java.simpleName})")
            Result.failure(VideoProviderException(safeMsg, errorCode = "NETWORK_ERROR", isRetryable = true, cause = e))
        } catch (e: Exception) {
            val safeMsg = SecretManager.redactSensitive(e.localizedMessage, apiKey).ifBlank { "Submission failed" }
            Log.e(TAG, "Video generation submission error: $safeMsg (${e::class.java.simpleName})")
            Result.failure(VideoProviderException(safeMsg, errorCode = "SUBMISSION_ERROR", isRetryable = false, cause = e))
        }
    }

    /**
     * Stateless operation status poll that survives process restarts using the persisted [operationName].
     */
    open suspend fun pollOperation(operationName: String): RemoteOperationPollResult = withContext(Dispatchers.IO) {
        val trimmedOp = operationName.trim()
        if (trimmedOp.isBlank()) {
            return@withContext RemoteOperationPollResult.Failed(
                errorCode = "INVALID_OPERATION",
                errorMessage = "Missing remote operation handle.",
                isRetryable = false
            )
        }

        val apiKey = resolveApiKey()
        if (apiKey.isNullOrBlank()) {
            return@withContext RemoteOperationPollResult.Failed(
                errorCode = "PROVIDER_NOT_CONFIGURED",
                errorMessage = "API Key not configured",
                isRetryable = false
            )
        }

        try {
            val pollUrl = "$baseUrl/${trimmedOp.trimStart('/')}"
            val req = Request.Builder()
                .url(pollUrl)
                .header("x-goog-api-key", apiKey)
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string() ?: ""
                if (!resp.isSuccessful) {
                    val classified = classifyHttpError(resp.code, "Polling")
                    return@withContext if (classified.isRetryable) {
                        RemoteOperationPollResult.TransientError(classified.message ?: "Transient polling error", classified.errorCode)
                    } else {
                        RemoteOperationPollResult.Failed(classified.errorCode, classified.message ?: "Polling failed", isRetryable = false)
                    }
                }

                val json = runCatching { gson.fromJson(bodyStr, JsonObject::class.java) }.getOrNull()
                    ?: return@withContext RemoteOperationPollResult.TransientError(
                        "Invalid JSON response while polling operation.",
                        errorCode = "INVALID_POLL_RESPONSE"
                    )

                val isDone = json.get("done")?.asBoolean ?: false
                if (!isDone) {
                    return@withContext RemoteOperationPollResult.Processing
                }

                val errorObj = json.getAsJsonObject("error")
                if (errorObj != null) {
                    val errCode = errorObj.get("code")?.asString ?: "PROVIDER_ERROR"
                    val errMsg = errorObj.get("message")?.asString ?: "Generation failed at provider"
                    val isRetryable = errCode in setOf("429", "500", "503", "UNAVAILABLE", "RESOURCE_EXHAUSTED", "DEADLINE_EXCEEDED")
                    return@withContext RemoteOperationPollResult.Failed(errCode, errMsg, isRetryable)
                }

                val responseObj = json.getAsJsonObject("response")
                val videoUri = responseObj?.get("videoUri")?.asString
                    ?: responseObj?.getAsJsonArray("generateVideoResponse")
                        ?.takeIf { it.size() > 0 }?.get(0)?.asJsonObject
                        ?.getAsJsonObject("video")?.get("uri")?.asString
                    ?: responseObj?.getAsJsonObject("video")?.get("uri")?.asString

                if (videoUri.isNullOrBlank()) {
                    return@withContext RemoteOperationPollResult.Failed(
                        errorCode = "MISSING_VIDEO_URI",
                        errorMessage = "Provider completed without returning a downloadable video URI.",
                        isRetryable = false
                    )
                }

                RemoteOperationPollResult.Completed(videoUri)
            }
        } catch (e: IOException) {
            val safeMsg = SecretManager.redactSensitive(e.localizedMessage, apiKey).ifBlank { "Polling network error" }
            Log.w(TAG, "Transient polling error for $trimmedOp: $safeMsg")
            RemoteOperationPollResult.TransientError(safeMsg, errorCode = "POLL_NETWORK_ERROR")
        } catch (e: Exception) {
            val safeMsg = SecretManager.redactSensitive(e.localizedMessage, apiKey).ifBlank { "Polling error" }
            Log.w(TAG, "Error querying operation status for $trimmedOp: $safeMsg")
            RemoteOperationPollResult.Failed("POLL_ERROR", safeMsg, isRetryable = false)
        }
    }

    /**
     * Stateless download directly from a persisted [videoUrl] with validation and HTTP retry classification.
     */
    open suspend fun downloadFromUrl(videoUrl: String, targetFile: File): Result<File> = withContext(Dispatchers.IO) {
        val trimmedUrl = videoUrl.trim()
        if (trimmedUrl.isBlank()) {
            return@withContext Result.failure(
                VideoProviderException("No download URL available.", errorCode = "MISSING_VIDEO_URI", isRetryable = false)
            )
        }

        val apiKey = resolveApiKey()
        try {
            val reqBuilder = Request.Builder().url(trimmedUrl)
            if (!apiKey.isNullOrBlank() && trimmedUrl.startsWith(baseUrl)) {
                reqBuilder.header("x-goog-api-key", apiKey)
            }
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful || resp.body == null) {
                    return@withContext Result.failure(classifyHttpError(resp.code, "Download"))
                }
                targetFile.parentFile?.mkdirs()
                FileOutputStream(targetFile).use { fos ->
                    resp.body!!.byteStream().copyTo(fos)
                }
            }
        } catch (e: VideoProviderException) {
            return@withContext Result.failure(e)
        } catch (e: IOException) {
            val safeMsg = SecretManager.redactSensitive(e.localizedMessage, apiKey).ifBlank { "Download network error" }
            return@withContext Result.failure(VideoProviderException(safeMsg, errorCode = "DOWNLOAD_NETWORK_ERROR", isRetryable = true, cause = e))
        } catch (e: Exception) {
            val safeMsg = SecretManager.redactSensitive(e.localizedMessage, apiKey).ifBlank { "Download failed" }
            return@withContext Result.failure(VideoProviderException(safeMsg, errorCode = "DOWNLOAD_ERROR", isRetryable = false, cause = e))
        }

        val validation = VideoAssetValidator.validateVideoFile(targetFile, autoDeleteIfCorrupt = true)
        if (!validation.isValid) {
            return@withContext Result.failure(
                VideoProviderException(
                    message = "Downloaded video failed validation: ${validation.errorMessage}",
                    errorCode = "CORRUPT_ASSET",
                    isRetryable = false
                )
            )
        }

        Result.success(targetFile)
    }

    override suspend fun submitGeneration(request: VideoGenerationRequest): Result<String> = withContext(Dispatchers.IO) {
        val opRes = submitLongRunningOperation(request)
        if (opRes.isFailure) {
            return@withContext Result.failure(opRes.exceptionOrNull() ?: IOException("Submission failed"))
        }
        val operationName = opRes.getOrThrow()
        val jobId = "job_veo_${UUID.randomUUID().toString().take(10)}"
        activeJobs[jobId] = GenerationJobStatus(
            jobId = jobId,
            status = JobStatus.SUBMITTED,
            progress = 0.0f,
            remoteResultUrl = operationName
        )
        jobRequests[jobId] = request
        Result.success(jobId)
    }

    override suspend fun getGenerationStatus(jobId: String): GenerationJobStatus = withContext(Dispatchers.IO) {
        val current = activeJobs[jobId]
            ?: return@withContext GenerationJobStatus(
                jobId = jobId,
                status = JobStatus.FAILED,
                errorCode = "JOB_NOT_FOUND",
                errorMessage = "Job ID $jobId was not found"
            )

        val operationName = current.remoteResultUrl
        if (operationName.isNullOrBlank()) {
            return@withContext current
        }

        when (val pollRes = pollOperation(operationName)) {
            RemoteOperationPollResult.Processing -> {
                val processing = current.copy(status = JobStatus.PROCESSING, progress = 0.0f)
                activeJobs[jobId] = processing
                processing
            }
            is RemoteOperationPollResult.Completed -> {
                val completed = current.copy(
                    status = JobStatus.COMPLETED,
                    progress = 1.0f,
                    remoteResultUrl = pollRes.videoUri
                )
                activeJobs[jobId] = completed
                completed
            }
            is RemoteOperationPollResult.Failed -> {
                val failed = current.copy(
                    status = JobStatus.FAILED,
                    errorCode = pollRes.errorCode,
                    errorMessage = pollRes.errorMessage
                )
                activeJobs[jobId] = failed
                failed
            }
            RemoteOperationPollResult.Cancelled -> {
                val cancelled = current.copy(status = JobStatus.CANCELLED)
                activeJobs[jobId] = cancelled
                cancelled
            }
            is RemoteOperationPollResult.TransientError -> current
        }
    }

    override suspend fun downloadResult(jobId: String, targetFile: File): Result<File> = withContext(Dispatchers.IO) {
        val status = activeJobs[jobId]
        if (status == null || status.status != JobStatus.COMPLETED) {
            return@withContext Result.failure(IllegalStateException("Job $jobId is not completed yet."))
        }
        val videoUrl = status.remoteResultUrl
        if (videoUrl.isNullOrBlank()) {
            return@withContext Result.failure(IOException("No download URL available for job $jobId"))
        }
        downloadFromUrl(videoUrl, targetFile)
    }

    override suspend fun cancelGeneration(jobId: String): Boolean {
        val existing = activeJobs[jobId] ?: return false
        activeJobs[jobId] = existing.copy(status = JobStatus.CANCELLED)
        return true
    }

    override suspend fun retryGeneration(jobId: String): Result<String> {
        val req = jobRequests[jobId] ?: return Result.failure(IllegalStateException("Original request not found"))
        return submitGeneration(req)
    }

    override fun cancel() {
        activeJobs.forEach { (id, status) ->
            if (status.status == JobStatus.SUBMITTED || status.status == JobStatus.PROCESSING) {
                activeJobs[id] = status.copy(status = JobStatus.CANCELLED)
            }
        }
    }

    override fun retry() {
        errorDetails = null
    }

    override suspend fun generateSceneVideo(
        prompt: String,
        style: VideoVisualStyle,
        durationSeconds: Float,
        aspectRatio: TtvAspectRatio,
        cameraDirection: CameraDirectionType,
        onProgress: (step: String, percent: Int) -> Unit
    ): ProviderResult<String> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            val err = "Video AI Provider Not Configured"
            errorDetails = err
            return@withContext ProviderResult.Failure(err, isRetryable = false)
        }

        val request = VideoGenerationRequest(
            prompt = prompt,
            duration = durationSeconds,
            aspectRatio = aspectRatio.label,
            cameraMotion = cameraDirection.displayName,
            style = style.displayName
        )

        onProgress("Submitting request to $providerName...", 10)
        val submitRes = submitGeneration(request)
        if (submitRes.isFailure) {
            val msg = submitRes.exceptionOrNull()?.localizedMessage ?: "Submission failed"
            return@withContext ProviderResult.Failure(msg, isRetryable = true)
        }

        val jobId = submitRes.getOrThrow()
        var currentStatus = getGenerationStatus(jobId)

        while (currentStatus.status != JobStatus.COMPLETED && currentStatus.status != JobStatus.FAILED && currentStatus.status != JobStatus.CANCELLED) {
            delay(1000)
            currentStatus = getGenerationStatus(jobId)
            onProgress("Generating video with $providerName: ${currentStatus.status.displayName}...", 50)
        }

        if (currentStatus.status == JobStatus.FAILED) {
            return@withContext ProviderResult.Failure(currentStatus.errorMessage ?: "Video generation failed", isRetryable = true)
        }
        if (currentStatus.status == JobStatus.CANCELLED) {
            return@withContext ProviderResult.Failure("Video generation cancelled", isRetryable = true)
        }

        val targetFile = File(context.cacheDir, "veo_${jobId}.mp4")
        val downloadRes = downloadResult(jobId, targetFile)
        if (downloadRes.isSuccess) {
            ProviderResult.Success(targetFile.absolutePath)
        } else {
            ProviderResult.Failure(downloadRes.exceptionOrNull()?.localizedMessage ?: "Download failed", isRetryable = true)
        }
    }

    companion object {
        private const val TAG = "RealVideoGenProvider"
    }
}
