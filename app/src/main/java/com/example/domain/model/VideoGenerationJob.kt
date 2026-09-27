package com.example.domain.model

enum class JobStatus(val displayName: String) {
    QUEUED("Queued"),
    SUBMITTED("Submitted"),
    PROCESSING("Processing"),
    DOWNLOADING("Downloading"),
    VALIDATING("Validating"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled")
}

data class GenerationJobStatus(
    val jobId: String,
    val status: JobStatus,
    val progress: Float = 0f,
    val remoteResultUrl: String? = null,
    val errorCode: String? = null,
    val errorMessage: String? = null
)

data class VideoGenerationJob(
    val jobId: String,
    val provider: String,
    val sceneId: String,
    val projectId: String,
    val sessionId: String,
    val submittedAt: Long = System.currentTimeMillis(),
    val status: JobStatus = JobStatus.QUEUED,
    val progress: Float = 0f,
    val remoteResultUrl: String? = null,
    val localAssetPath: String? = null,
    val errorCode: String? = null,
    val errorMessage: String? = null,
    val retryCount: Int = 0
)
