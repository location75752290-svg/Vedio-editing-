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
 * RealVideoGenerationProvider:
 * Production video generation provider implementing asynchronous generation,
 * job status polling, secure secret handling, health checks, and download validation.
 */
class RealVideoGenerationProvider(
    private val context: Context
) : VideoGenerationProvider {

    override val providerName: String = "Google Veo 2 / 3.1 Cloud API"
    override val providerId: String = "google_veo"
    override var errorDetails: String? = null

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    // Thread-safe in-memory status tracking for active sessions
    private val activeJobs = ConcurrentHashMap<String, GenerationJobStatus>()
    private val jobRequests = ConcurrentHashMap<String, VideoGenerationRequest>()

    override fun isConfigured(): Boolean {
        // Securely query SecretManager without exposing secrets
        val apiKey = SecretManager.getVideoApiKey(context)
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
            val probeUrl = "https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey"
            val request = Request.Builder().url(probeUrl).get().build()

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
                errorMessage = "Network failure: ${e.localizedMessage}",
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
                errorMessage = e.localizedMessage,
                capabilities = capabilities()
            )
        }
    }

    override suspend fun submitGeneration(request: VideoGenerationRequest): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = SecretManager.getVideoApiKey(context)
        if (apiKey.isNullOrBlank()) {
            val err = "Video AI Provider Not Configured. Please configure API keys securely."
            errorDetails = err
            return@withContext Result.failure(IllegalStateException(err))
        }

        try {
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/veo-2.0-generate-001:predictLongRunning?key=$apiKey"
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
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(httpReq).execute().use { resp ->
                val bodyStr = resp.body?.string() ?: ""
                if (!resp.isSuccessful) {
                    val errMsg = "Provider request failed (HTTP ${resp.code}): $bodyStr"
                    Log.e(TAG, errMsg)
                    return@withContext Result.failure(IOException(errMsg))
                }

                val json = gson.fromJson(bodyStr, JsonObject::class.java)
                val operationName = json.get("name")?.asString ?: "operations/${UUID.randomUUID()}"

                val jobId = "job_veo_${UUID.randomUUID().toString().take(10)}"
                val initialStatus = GenerationJobStatus(
                    jobId = jobId,
                    status = JobStatus.SUBMITTED,
                    progress = 0.0f,
                    remoteResultUrl = operationName
                )
                activeJobs[jobId] = initialStatus
                jobRequests[jobId] = request

                Log.i(TAG, "Submitted video generation job $jobId, operation: $operationName")
                Result.success(jobId)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Video generation submission error: ${e.localizedMessage}", e)
            Result.failure(e)
        }
    }

    override suspend fun getGenerationStatus(jobId: String): GenerationJobStatus = withContext(Dispatchers.IO) {
        val current = activeJobs[jobId]
        if (current == null) {
            return@withContext GenerationJobStatus(
                jobId = jobId,
                status = JobStatus.FAILED,
                errorCode = "JOB_NOT_FOUND",
                errorMessage = "Job ID $jobId was not found"
            )
        }

        val operationName = current.remoteResultUrl
        if (operationName.isNullOrBlank()) {
            return@withContext current
        }

        val apiKey = SecretManager.getVideoApiKey(context)
        if (apiKey.isNullOrBlank()) {
            val failed = current.copy(status = JobStatus.FAILED, errorMessage = "API Key not configured")
            activeJobs[jobId] = failed
            return@withContext failed
        }

        try {
            val pollUrl = "https://generativelanguage.googleapis.com/v1beta/$operationName?key=$apiKey"
            val req = Request.Builder().url(pollUrl).get().build()

            httpClient.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string() ?: ""
                if (!resp.isSuccessful) {
                    val failed = current.copy(
                        status = JobStatus.FAILED,
                        errorMessage = "Polling error HTTP ${resp.code}: $bodyStr"
                    )
                    activeJobs[jobId] = failed
                    return@withContext failed
                }

                val json = gson.fromJson(bodyStr, JsonObject::class.java)
                val isDone = json.get("done")?.asBoolean ?: false

                if (!isDone) {
                    // Actual provider state: PROCESSING without fake progress percentage
                    val processing = current.copy(
                        status = JobStatus.PROCESSING,
                        progress = 0.0f
                    )
                    activeJobs[jobId] = processing
                    return@withContext processing
                }

                val errorObj = json.getAsJsonObject("error")
                if (errorObj != null) {
                    val errCode = errorObj.get("code")?.asString ?: "UNKNOWN"
                    val errMsg = errorObj.get("message")?.asString ?: "Generation failed at provider"
                    val failed = current.copy(
                        status = JobStatus.FAILED,
                        errorCode = errCode,
                        errorMessage = errMsg
                    )
                    activeJobs[jobId] = failed
                    return@withContext failed
                }

                val responseObj = json.getAsJsonObject("response")
                val videoUri = responseObj?.get("videoUri")?.asString
                    ?: responseObj?.getAsJsonArray("generateVideoResponse")
                        ?.get(0)?.asJsonObject?.getAsJsonObject("video")?.get("uri")?.asString
                    ?: responseObj?.getAsJsonObject("video")?.get("uri")?.asString

                val completed = current.copy(
                    status = JobStatus.COMPLETED,
                    progress = 1.0f,
                    remoteResultUrl = videoUri
                )
                activeJobs[jobId] = completed
                return@withContext completed
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error querying generation status for $jobId: ${e.localizedMessage}")
            current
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

        try {
            val req = Request.Builder().url(videoUrl).build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful || resp.body == null) {
                    return@withContext Result.failure(IOException("Download failed with HTTP ${resp.code}"))
                }
                targetFile.parentFile?.mkdirs()
                FileOutputStream(targetFile).use { fos ->
                    resp.body!!.byteStream().copyTo(fos)
                }
            }
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }

        // Run validation immediately!
        val validation = VideoAssetValidator.validateVideoFile(targetFile, autoDeleteIfCorrupt = true)
        if (!validation.isValid) {
            return@withContext Result.failure(IOException("Downloaded video failed validation: ${validation.errorMessage}"))
        }

        Result.success(targetFile)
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
