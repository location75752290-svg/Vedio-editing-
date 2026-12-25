package com.example.engine

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.example.domain.db.AppDatabase
import com.example.domain.db.ProjectSnapshotEntity
import com.example.domain.model.CharacterProfile
import com.example.domain.model.DirectorBrief
import com.example.domain.model.DirectorStoryboardPlan
import com.example.domain.model.DirectorStudioSnapshotState
import com.example.domain.model.ProjectSnapshot
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

enum class SnapshotErrorReason {
    EMPTY_JSON,
    TOO_LARGE,
    CORRUPT_JSON,
    INCOMPATIBLE_SCHEMA,
    INVALID_DATA,
    NOT_FOUND,
    DATABASE_ERROR
}

sealed class SnapshotResult<out T> {
    data class Success<T>(val data: T) : SnapshotResult<T>()
    data class Error(
        val reason: SnapshotErrorReason,
        val message: String,
        val cause: Throwable? = null
    ) : SnapshotResult<Nothing>()
}

/**
 * ProjectSnapshotManager:
 * Manages Room-persisted project checkpoints in `project_snapshots` with:
 * - Real serialized state validation (rejects empty, `"{}"`, corrupt, oversized, and incompatible JSON)
 * - Atomic save + bounded retention pruning inside Room transactions
 * - Protection ensuring the latest valid snapshot is never deleted during cleanup
 * - Non-destructive validated restoration
 */
class ProjectSnapshotManager(
    private val context: Context,
    private val maxSnapshotJsonBytes: Int = DEFAULT_MAX_SNAPSHOT_JSON_BYTES,
    private val maxSnapshotsPerProject: Int = DEFAULT_MAX_SNAPSHOTS_PER_PROJECT
) {

    private val db = AppDatabase.getDatabase(context.applicationContext)
    private val snapshotDao = db.projectSnapshotDao()
    private val gson: Gson = GsonBuilder().serializeNulls().create()

    fun getSnapshotsForProject(projectId: String): Flow<List<ProjectSnapshot>> {
        return snapshotDao.getSnapshotsForProject(projectId).map { entities ->
            entities.map { entity -> entity.toDomain() }
        }
    }

    suspend fun getSnapshotsForProjectOnce(projectId: String): SnapshotResult<List<ProjectSnapshot>> =
        withContext(Dispatchers.IO) {
            val trimmedId = projectId.trim()
            if (trimmedId.isBlank()) {
                return@withContext SnapshotResult.Error(
                    SnapshotErrorReason.INVALID_DATA,
                    "Project ID cannot be blank."
                )
            }
            try {
                val list = snapshotDao.getSnapshotsForProjectOnce(trimmedId).map { it.toDomain() }
                SnapshotResult.Success(list)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to list snapshots for '$trimmedId'", e)
                SnapshotResult.Error(
                    SnapshotErrorReason.DATABASE_ERROR,
                    "Failed to load snapshots: ${e.message ?: "Unknown error"}",
                    e
                )
            }
        }

    suspend fun getSnapshotById(snapshotId: String): SnapshotResult<ProjectSnapshot> =
        withContext(Dispatchers.IO) {
            val trimmedId = snapshotId.trim()
            if (trimmedId.isBlank()) {
                return@withContext SnapshotResult.Error(
                    SnapshotErrorReason.INVALID_DATA,
                    "Snapshot ID cannot be blank."
                )
            }
            try {
                val entity = snapshotDao.getSnapshotById(trimmedId)
                    ?: return@withContext SnapshotResult.Error(
                        SnapshotErrorReason.NOT_FOUND,
                        "Snapshot '$trimmedId' not found."
                    )
                SnapshotResult.Success(entity.toDomain())
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load snapshot '$trimmedId'", e)
                SnapshotResult.Error(
                    SnapshotErrorReason.DATABASE_ERROR,
                    "Failed to load snapshot: ${e.message ?: "Unknown error"}",
                    e
                )
            }
        }

    /**
     * Serializes and persists real AI Director Studio state (brief, characters, storyboard plan)
     * inside a Room transaction with bounded retention pruning.
     */
    suspend fun saveDirectorSnapshot(
        brief: DirectorBrief,
        characters: List<CharacterProfile>,
        storyboardPlan: DirectorStoryboardPlan,
        isStyleLocked: Boolean = true,
        title: String,
        description: String = "",
        maxRetention: Int = maxSnapshotsPerProject
    ): SnapshotResult<ProjectSnapshot> = withContext(Dispatchers.IO) {
        val projectId = brief.id.trim()
        if (projectId.isBlank()) {
            return@withContext SnapshotResult.Error(
                SnapshotErrorReason.INVALID_DATA,
                "Director project ID cannot be blank."
            )
        }
        val state = DirectorStudioSnapshotState(
            schemaVersion = CURRENT_DIRECTOR_SCHEMA_VERSION,
            projectId = projectId,
            brief = brief,
            characters = characters,
            storyboardPlan = storyboardPlan,
            isStyleLocked = isStyleLocked,
            savedAtMs = System.currentTimeMillis()
        )
        val rawJson = try {
            gson.toJson(state)
        } catch (e: Exception) {
            return@withContext SnapshotResult.Error(
                SnapshotErrorReason.CORRUPT_JSON,
                "Failed to serialize director state: ${e.message ?: "Unknown error"}",
                e
            )
        }
        val safeTitle = title.trim().ifBlank { "Director Snapshot" }
        val safeDesc = description.trim().ifBlank {
            "Checkpoint for ${brief.projectTitle.ifBlank { "AI Director Project" }}"
        }
        saveValidatedSnapshot(
            projectId = projectId,
            title = safeTitle,
            description = safeDesc,
            sceneCount = storyboardPlan.sceneList.size,
            stateJson = rawJson,
            maxRetention = maxRetention
        )
    }

    /**
     * Backward-compatible overload that rejects empty/`"{}"`/corrupt/oversized payloads explicitly.
     */
    suspend fun saveSnapshot(
        projectId: String,
        title: String,
        description: String,
        sceneCount: Int,
        stateJson: String
    ): ProjectSnapshot {
        return when (
            val result = saveValidatedSnapshot(
                projectId = projectId,
                title = title,
                description = description,
                sceneCount = sceneCount,
                stateJson = stateJson
            )
        ) {
            is SnapshotResult.Success -> result.data
            is SnapshotResult.Error -> throw IllegalArgumentException("${result.reason}: ${result.message}", result.cause)
        }
    }

    /**
     * Validates payload JSON & bounds, persists the snapshot, and prunes older snapshots
     * in a single Room transaction (never pruning the latest valid snapshot or any project media).
     */
    suspend fun saveValidatedSnapshot(
        projectId: String,
        title: String,
        description: String,
        sceneCount: Int,
        stateJson: String,
        maxRetention: Int = maxSnapshotsPerProject
    ): SnapshotResult<ProjectSnapshot> = withContext(Dispatchers.IO) {
        val trimmedProjectId = projectId.trim()
        if (trimmedProjectId.isBlank()) {
            return@withContext SnapshotResult.Error(
                SnapshotErrorReason.INVALID_DATA,
                "Project ID cannot be blank."
            )
        }

        val validation = validateGenericNonEmptySnapshotJson(stateJson, maxSnapshotJsonBytes)
        if (validation is SnapshotResult.Error) {
            return@withContext validation
        }

        val safeTitle = title.trim().ifBlank { "Project Snapshot" }
        val safeDescription = description.trim()
        val now = System.currentTimeMillis()
        val snapshot = ProjectSnapshot(
            id = UUID.randomUUID().toString(),
            projectId = trimmedProjectId,
            title = safeTitle,
            description = safeDescription,
            timestamp = now,
            sceneCount = sceneCount.coerceAtLeast(0),
            stateJson = stateJson
        )

        try {
            db.withTransaction {
                snapshotDao.insertSnapshot(
                    ProjectSnapshotEntity(
                        id = snapshot.id,
                        projectId = snapshot.projectId,
                        title = snapshot.title,
                        description = snapshot.description,
                        timestampMs = snapshot.timestamp,
                        sceneCount = snapshot.sceneCount,
                        stateJson = snapshot.stateJson
                    )
                )
                pruneProjectSnapshotsInTransaction(trimmedProjectId, maxRetention)
            }
            SnapshotResult.Success(snapshot)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save snapshot for '$trimmedProjectId'", e)
            SnapshotResult.Error(
                SnapshotErrorReason.DATABASE_ERROR,
                "Failed to save snapshot: ${e.message ?: "Unknown error"}",
                e
            )
        }
    }

    /**
     * Loads and validates an AI Director Studio snapshot by ID.
     * Never overwrites active state or returns a blank state on failure.
     */
    suspend fun restoreDirectorSnapshot(snapshotId: String): SnapshotResult<DirectorStudioSnapshotState> =
        withContext(Dispatchers.IO) {
            when (val lookup = getSnapshotById(snapshotId)) {
                is SnapshotResult.Error -> lookup
                is SnapshotResult.Success -> parseAndValidateDirectorState(lookup.data.stateJson)
            }
        }

    /**
     * Strictly parses and validates a serialized [DirectorStudioSnapshotState] JSON payload.
     */
    fun parseAndValidateDirectorState(rawJson: String): SnapshotResult<DirectorStudioSnapshotState> {
        val objResult = parseNonEmptySnapshotObject(rawJson, maxSnapshotJsonBytes)
        val obj = when (objResult) {
            is SnapshotResult.Success -> objResult.data
            is SnapshotResult.Error -> return objResult
        }

        val versionEl = obj.get("schemaVersion")
        if (versionEl != null && !versionEl.isJsonNull) {
            if (!versionEl.isJsonPrimitive || !versionEl.asJsonPrimitive.isNumber) {
                return SnapshotResult.Error(
                    SnapshotErrorReason.INCOMPATIBLE_SCHEMA,
                    "Snapshot schemaVersion must be numeric."
                )
            }
            val version = runCatching { versionEl.asInt }.getOrElse { -1 }
            if (version != CURRENT_DIRECTOR_SCHEMA_VERSION) {
                return SnapshotResult.Error(
                    SnapshotErrorReason.INCOMPATIBLE_SCHEMA,
                    "Unsupported director snapshot schemaVersion: $version"
                )
            }
        }

        val projectIdEl = obj.get("projectId")
        if (projectIdEl == null || !projectIdEl.isJsonPrimitive || !projectIdEl.asJsonPrimitive.isString || projectIdEl.asString.isBlank()) {
            return SnapshotResult.Error(
                SnapshotErrorReason.INVALID_DATA,
                "Director snapshot is missing a valid projectId."
            )
        }

        val briefEl = obj.get("brief")
        val planEl = obj.get("storyboardPlan")
        if (briefEl == null || !briefEl.isJsonObject || planEl == null || !planEl.isJsonObject) {
            return SnapshotResult.Error(
                SnapshotErrorReason.INCOMPATIBLE_SCHEMA,
                "Snapshot does not contain valid AI Director brief and storyboardPlan data."
            )
        }

        val briefObj = briefEl.asJsonObject
        val briefIdEl = briefObj.get("id")
        if (briefIdEl == null || !briefIdEl.isJsonPrimitive || !briefIdEl.asJsonPrimitive.isString || briefIdEl.asString.isBlank()) {
            return SnapshotResult.Error(
                SnapshotErrorReason.INVALID_DATA,
                "Director snapshot brief is missing a valid project id."
            )
        }

        val planObj = planEl.asJsonObject
        val sceneListEl = planObj.get("sceneList")
        if (sceneListEl == null || !sceneListEl.isJsonArray) {
            return SnapshotResult.Error(
                SnapshotErrorReason.INCOMPATIBLE_SCHEMA,
                "Director snapshot storyboardPlan is missing sceneList."
            )
        }

        val charsEl = obj.get("characters")
        if (charsEl != null && !charsEl.isJsonNull && !charsEl.isJsonArray) {
            return SnapshotResult.Error(
                SnapshotErrorReason.CORRUPT_JSON,
                "Director snapshot characters field must be an array."
            )
        }

        return try {
            val parsed = gson.fromJson(obj, DirectorStudioSnapshotState::class.java)
                ?: return SnapshotResult.Error(
                    SnapshotErrorReason.CORRUPT_JSON,
                    "Snapshot deserialization returned null."
                )
            SnapshotResult.Success(sanitizeDirectorState(parsed))
        } catch (e: Exception) {
            Log.w(TAG, "Director snapshot deserialization failed: ${e.message}")
            SnapshotResult.Error(
                SnapshotErrorReason.CORRUPT_JSON,
                "Snapshot data is corrupted or incompatible.",
                e
            )
        }
    }

    /**
     * Enforces bounded snapshot retention for a project inside a Room transaction while
     * preserving the newest valid snapshot and never touching any media files.
     */
    suspend fun pruneSnapshotsForProject(
        projectId: String,
        maxRetention: Int = maxSnapshotsPerProject
    ): SnapshotResult<Int> = withContext(Dispatchers.IO) {
        val trimmedId = projectId.trim()
        if (trimmedId.isBlank()) {
            return@withContext SnapshotResult.Error(
                SnapshotErrorReason.INVALID_DATA,
                "Project ID cannot be blank."
            )
        }
        try {
            val deletedCount = db.withTransaction {
                pruneProjectSnapshotsInTransaction(trimmedId, maxRetention)
            }
            SnapshotResult.Success(deletedCount)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to prune snapshots for '$trimmedId'", e)
            SnapshotResult.Error(
                SnapshotErrorReason.DATABASE_ERROR,
                "Failed to prune snapshots: ${e.message ?: "Unknown error"}",
                e
            )
        }
    }

    private suspend fun pruneProjectSnapshotsInTransaction(
        projectId: String,
        maxRetention: Int
    ): Int {
        val boundedRetention = maxRetention.coerceAtLeast(1)
        val ordered = snapshotDao.getSnapshotsForProjectOnce(projectId)
        if (ordered.size <= boundedRetention) return 0

        // Always identify and protect the newest valid snapshot from deletion.
        val latestValidId = ordered.firstOrNull { isValidStoredSnapshotPayload(it.stateJson, maxSnapshotJsonBytes) }?.id

        val keepIds = LinkedHashSet<String>(boundedRetention + 1)
        if (latestValidId != null) {
            keepIds.add(latestValidId)
        }
        for (entity in ordered) {
            if (keepIds.size >= boundedRetention) break
            keepIds.add(entity.id)
        }

        val idsToDelete = ordered
            .asSequence()
            .filter { it.id !in keepIds && it.id != latestValidId }
            .map { it.id }
            .toList()

        if (idsToDelete.isNotEmpty()) {
            snapshotDao.deleteSnapshotsByIds(idsToDelete)
        }
        return idsToDelete.size
    }

    suspend fun deleteSnapshot(snapshotId: String): SnapshotResult<Unit> = withContext(Dispatchers.IO) {
        val trimmedId = snapshotId.trim()
        if (trimmedId.isBlank()) {
            return@withContext SnapshotResult.Error(SnapshotErrorReason.INVALID_DATA, "Snapshot ID cannot be blank.")
        }
        try {
            snapshotDao.deleteSnapshotById(trimmedId)
            SnapshotResult.Success(Unit)
        } catch (e: Exception) {
            SnapshotResult.Error(SnapshotErrorReason.DATABASE_ERROR, "Failed to delete snapshot: ${e.message}", e)
        }
    }

    suspend fun renameSnapshot(snapshotId: String, newTitle: String): SnapshotResult<Unit> = withContext(Dispatchers.IO) {
        val trimmedId = snapshotId.trim()
        val trimmedTitle = newTitle.trim()
        if (trimmedId.isBlank() || trimmedTitle.isBlank()) {
            return@withContext SnapshotResult.Error(SnapshotErrorReason.INVALID_DATA, "Snapshot ID and title are required.")
        }
        try {
            snapshotDao.renameSnapshot(trimmedId, trimmedTitle)
            SnapshotResult.Success(Unit)
        } catch (e: Exception) {
            SnapshotResult.Error(SnapshotErrorReason.DATABASE_ERROR, "Failed to rename snapshot: ${e.message}", e)
        }
    }

    @Suppress("UNNECESSARY_ELVIS", "USELESS_ELVIS")
    private fun sanitizeDirectorState(raw: DirectorStudioSnapshotState): DirectorStudioSnapshotState {
        val safeBrief = raw.brief.copy(
            projectTitle = (raw.brief.projectTitle ?: "Untitled Project").ifBlank { "Untitled Project" },
            concept = raw.brief.concept ?: "",
            genre = raw.brief.genre ?: "",
            audience = raw.brief.audience ?: "",
            mood = raw.brief.mood ?: "",
            language = raw.brief.language ?: "English (US)",
            voiceStyle = raw.brief.voiceStyle ?: "",
            musicStyle = raw.brief.musicStyle ?: "",
            cameraStyle = raw.brief.cameraStyle ?: "",
            pacing = raw.brief.pacing ?: "",
            rawScriptInput = raw.brief.rawScriptInput ?: ""
        )
        val safeChars = (raw.characters ?: emptyList()).filterNotNull().map { ch ->
            ch.copy(
                id = ch.id ?: UUID.randomUUID().toString(),
                name = ch.name ?: "Character",
                role = ch.role ?: "Protagonist",
                description = ch.description ?: "",
                appearance = ch.appearance ?: "",
                clothing = ch.clothing ?: "",
                hair = ch.hair ?: "",
                skinTone = ch.skinTone ?: "",
                personality = ch.personality ?: "",
                voiceProfileId = ch.voiceProfileId ?: "voice_en_m_cinematic",
                ageRange = ch.ageRange ?: "20s",
                referenceImageUri = ch.referenceImageUri ?: "",
                referenceImages = (ch.referenceImages ?: emptyList()).filterNotNull(),
                colorIdentity = ch.colorIdentity ?: "#00E5FF",
                expressionSets = (ch.expressionSets ?: emptyList()).filterNotNull(),
                wardrobeSets = (ch.wardrobeSets ?: emptyList()).filterNotNull(),
                poseSets = (ch.poseSets ?: emptyList()).filterNotNull()
            )
        }
        val safePlan = raw.storyboardPlan.copy(
            brief = safeBrief,
            logline = raw.storyboardPlan.logline ?: "",
            storyArc = raw.storyboardPlan.storyArc ?: "",
            hook = raw.storyboardPlan.hook ?: "",
            actStructure = raw.storyboardPlan.actStructure ?: "",
            sceneList = (raw.storyboardPlan.sceneList ?: emptyList()).filterNotNull(),
            shotPlans = (raw.storyboardPlan.shotPlans ?: emptyList()).filterNotNull(),
            emotionalBeats = (raw.storyboardPlan.emotionalBeats ?: emptyList()).filterNotNull(),
            characters = (raw.storyboardPlan.characters ?: safeChars).filterNotNull(),
            musicCue = raw.storyboardPlan.musicCue ?: "",
            sfxCue = raw.storyboardPlan.sfxCue ?: "",
            dialogueLines = (raw.storyboardPlan.dialogueLines ?: emptyList()).filterNotNull(),
            narrationLines = (raw.storyboardPlan.narrationLines ?: emptyList()).filterNotNull()
        )
        return raw.copy(
            projectId = (raw.projectId ?: safeBrief.id).ifBlank { safeBrief.id },
            brief = safeBrief,
            characters = safeChars,
            storyboardPlan = safePlan
        )
    }

    private fun ProjectSnapshotEntity.toDomain() = ProjectSnapshot(
        id = id,
        projectId = projectId,
        title = title,
        description = description,
        timestamp = timestampMs,
        sceneCount = sceneCount,
        stateJson = stateJson
    )

    companion object {
        private const val TAG = "ProjectSnapshotManager"
        const val DEFAULT_MAX_SNAPSHOT_JSON_BYTES = 1_500_000
        const val DEFAULT_MAX_SNAPSHOTS_PER_PROJECT = 15
        private const val CURRENT_DIRECTOR_SCHEMA_VERSION = 1

        internal fun parseNonEmptySnapshotObject(
            rawJson: String,
            maxBytes: Int = DEFAULT_MAX_SNAPSHOT_JSON_BYTES
        ): SnapshotResult<JsonObject> {
            if (rawJson.isBlank()) {
                return SnapshotResult.Error(SnapshotErrorReason.EMPTY_JSON, "Snapshot JSON is empty.")
            }
            if (rawJson.toByteArray(Charsets.UTF_8).size > maxBytes) {
                return SnapshotResult.Error(
                    SnapshotErrorReason.TOO_LARGE,
                    "Snapshot JSON exceeds maximum size limit of $maxBytes bytes."
                )
            }
            val parsed = try {
                JsonParser.parseString(rawJson)
            } catch (e: JsonParseException) {
                return SnapshotResult.Error(SnapshotErrorReason.CORRUPT_JSON, "Snapshot contains invalid JSON.", e)
            } catch (e: IllegalStateException) {
                return SnapshotResult.Error(SnapshotErrorReason.CORRUPT_JSON, "Snapshot JSON could not be parsed.", e)
            }
            if (!parsed.isJsonObject) {
                return SnapshotResult.Error(SnapshotErrorReason.CORRUPT_JSON, "Snapshot JSON root must be an object.")
            }
            val obj = parsed.asJsonObject
            if (obj.size() == 0) {
                return SnapshotResult.Error(
                    SnapshotErrorReason.INVALID_DATA,
                    "Snapshot payload cannot be an empty '{}' object."
                )
            }
            return SnapshotResult.Success(obj)
        }

        internal fun validateGenericNonEmptySnapshotJson(
            rawJson: String,
            maxBytes: Int = DEFAULT_MAX_SNAPSHOT_JSON_BYTES
        ): SnapshotResult<JsonObject> {
            return parseNonEmptySnapshotObject(rawJson, maxBytes)
        }

        internal fun isValidStoredSnapshotPayload(
            rawJson: String,
            maxBytes: Int = DEFAULT_MAX_SNAPSHOT_JSON_BYTES
        ): Boolean {
            return parseNonEmptySnapshotObject(rawJson, maxBytes) is SnapshotResult.Success
        }
    }
}
