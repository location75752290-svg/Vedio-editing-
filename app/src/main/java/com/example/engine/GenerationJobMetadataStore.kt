package com.example.engine

import android.content.Context
import android.util.Log
import com.example.domain.model.VideoGenerationRequest
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

enum class GenerationSubmissionPhase {
    NOT_SUBMITTED,
    SUBMISSION_IN_FLIGHT,
    REMOTE_OPERATION_ACCEPTED,
    DOWNLOAD_READY,
    COMPLETED,
    CANCELLED,
    FAILED_TRANSIENT,
    FAILED_PERMANENT,
    SUBMISSION_OUTCOME_UNKNOWN
}

data class VideoGenerationJobMetadata(
    @SerializedName("schemaVersion") val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    @SerializedName("jobId") val jobId: String,
    @SerializedName("projectId") val projectId: String,
    @SerializedName("sceneId") val sceneId: String,
    @SerializedName("provider") val provider: String,
    @SerializedName("request") val request: VideoGenerationRequest,
    @SerializedName("idempotencyKey") val idempotencyKey: String,
    @SerializedName("submissionPhase") val submissionPhase: GenerationSubmissionPhase = GenerationSubmissionPhase.NOT_SUBMITTED,
    @SerializedName("remoteOperationName") val remoteOperationName: String? = null,
    @SerializedName("remoteDownloadUrl") val remoteDownloadUrl: String? = null,
    @SerializedName("isRetryableFailure") val isRetryableFailure: Boolean = true,
    @SerializedName("lastErrorCode") val lastErrorCode: String? = null,
    @SerializedName("lastErrorMessage") val lastErrorMessage: String? = null,
    @SerializedName("updatedAtMs") val updatedAtMs: Long = System.currentTimeMillis()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

/**
 * Atomic, schema-neutral JSON sidecar store for video generation request parameters
 * and remote operation resumption handles, keeping Room v6 schema completely unchanged.
 */
open class GenerationJobMetadataStore(
    private val context: Context
) {
    private val gson = Gson()
    private val safeIdRegex = Regex("^[A-Za-z0-9._-]+$")

    internal open val storeDir: File
        get() = File(context.filesDir, STORE_DIR_RELATIVE_PATH).apply { if (!exists()) mkdirs() }

    private fun resolveFile(jobId: String): File {
        val trimmed = jobId.trim()
        require(trimmed.isNotEmpty() && !trimmed.contains("..") && safeIdRegex.matches(trimmed)) {
            "Invalid generation jobId for metadata store: '$jobId'"
        }
        val dir = storeDir.canonicalFile
        val candidate = File(dir, "$trimmed.json").canonicalFile
        require(candidate.parentFile == dir) {
            "Metadata file path escapes store directory for jobId '$jobId'"
        }
        return candidate
    }

    open fun save(metadata: VideoGenerationJobMetadata): Result<Unit> {
        return try {
            val target = resolveFile(metadata.jobId)
            val tmp = File(target.parentFile, "${target.name}.tmp")
            val json = gson.toJson(metadata.copy(updatedAtMs = System.currentTimeMillis()))
            val bytes = json.toByteArray(Charsets.UTF_8)
            FileOutputStream(tmp).use { fos ->
                fos.write(bytes)
                fos.flush()
                runCatching { fos.fd.sync() }
            }
            if (!tmp.renameTo(target)) {
                if (target.exists() && !target.delete()) {
                    tmp.delete()
                    return Result.failure(IOException("Unable to replace existing metadata file for job '${metadata.jobId}'"))
                }
                if (!tmp.renameTo(target)) {
                    tmp.delete()
                    return Result.failure(IOException("Atomic rename failed for metadata file of job '${metadata.jobId}'"))
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to persist metadata for job '${metadata.jobId}': ${e.message}", e)
            Result.failure(e)
        }
    }

    open fun load(jobId: String): VideoGenerationJobMetadata? {
        return try {
            val file = resolveFile(jobId)
            if (!file.exists() || !file.isFile) return null
            val parsed = gson.fromJson(file.readText(Charsets.UTF_8), VideoGenerationJobMetadata::class.java)
            if (parsed == null || parsed.jobId.isBlank() || parsed.request.prompt.isBlank()) {
                Log.w(TAG, "Ignoring incomplete/corrupt generation job metadata for '$jobId'")
                null
            } else {
                parsed
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load generation job metadata for '$jobId': ${e.message}")
            null
        }
    }

    open fun delete(jobId: String): Boolean {
        return try {
            val file = resolveFile(jobId)
            val tmp = File(file.parentFile, "${file.name}.tmp")
            var removed = false
            if (tmp.exists()) {
                removed = tmp.delete() || removed
            }
            if (file.exists()) {
                removed = file.delete() || removed
            }
            removed
        } catch (e: Exception) {
            Log.w(TAG, "Failed deleting metadata for job '$jobId': ${e.message}")
            false
        }
    }

    open fun deleteForProject(projectId: String): Int {
        val trimmed = projectId.trim()
        if (trimmed.isEmpty()) return 0
        var count = 0
        val dir = storeDir
        dir.listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach
            if (file.name.endsWith(".json")) {
                val parsed = runCatching {
                    gson.fromJson(file.readText(Charsets.UTF_8), VideoGenerationJobMetadata::class.java)
                }.getOrNull()
                if (parsed?.projectId == trimmed) {
                    if (file.delete()) count++
                    File(dir, "${file.name}.tmp").takeIf { it.exists() }?.delete()
                }
            }
        }
        return count
    }

    /**
     * Removes stale `.tmp` files and `.json` sidecars whose jobId no longer exists in Room.
     */
    open fun cleanupOrphans(validJobIds: Set<String>, maxTmpAgeMs: Long = 0L): Int {
        var removed = 0
        val now = System.currentTimeMillis()
        val dir = storeDir
        dir.listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach
            when {
                file.name.endsWith(".json.tmp") -> {
                    val age = now - file.lastModified()
                    if (maxTmpAgeMs <= 0L || age >= maxTmpAgeMs) {
                        if (file.delete()) removed++
                    }
                }
                file.name.endsWith(".json") -> {
                    val jobId = file.name.removeSuffix(".json")
                    if (jobId !in validJobIds) {
                        if (file.delete()) removed++
                    }
                }
            }
        }
        return removed
    }

    open fun listStoredJobIds(): List<String> {
        return storeDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            ?.map { it.name.removeSuffix(".json") }
            ?: emptyList()
    }

    companion object {
        private const val TAG = "GenJobMetadataStore"
        const val STORE_DIR_RELATIVE_PATH = "ttv_cache/generation_jobs"
    }
}
