package com.example.engine

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.example.domain.db.AppDatabase
import com.example.domain.db.ProjectSnapshotEntity
import com.example.domain.model.CameraDirectionType
import com.example.domain.model.MediaSourceType
import com.example.domain.model.TextToVideoProject
import com.example.domain.model.TextToVideoScene
import com.example.domain.model.TtvAspectRatio
import com.example.domain.model.TtvCharacter
import com.example.domain.model.TtvMusicConfig
import com.example.domain.model.TtvProjectStatus
import com.example.domain.model.TtvVoiceProfile
import com.example.domain.model.VersionSnapshot
import com.example.domain.model.VideoPromptCategory
import com.example.domain.model.VideoVisualStyle
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * TextToVideoVersionManager:
 * Manages durable, validated version snapshots for Text-to-Video projects.
 * - Serializes complete TextToVideoProject state (never project ID stubs or fabricated defaults)
 * - Persists checkpoints into Room `project_snapshots` (when Context is provided) inside transactions
 *   with bounded retention and latest-valid-snapshot protection
 * - Validates and restores original project ID, title, prompt, scenes, narration, visual specs,
 *   status, and timeline data via typed [SnapshotResult]
 */
class TextToVideoVersionManager(
    context: Context? = null,
    private val maxSnapshotJsonBytes: Int = ProjectSnapshotManager.DEFAULT_MAX_SNAPSHOT_JSON_BYTES,
    private val maxSnapshotsPerProject: Int = ProjectSnapshotManager.DEFAULT_MAX_SNAPSHOTS_PER_PROJECT
) {

    private val appContext = context?.applicationContext
    private val db: AppDatabase? by lazy { appContext?.let { AppDatabase.getDatabase(it) } }
    private val gson: Gson = GsonBuilder().serializeNulls().create()

    // Per-project in-memory store used only when constructed without Context (e.g. pure unit tests)
    private val inMemorySnapshotsByProject = LinkedHashMap<String, MutableList<VersionSnapshot>>()
    private val inMemorySignal = MutableStateFlow(0L)

    fun observeSnapshotsForProject(projectId: String): Flow<List<VersionSnapshot>> {
        val trimmedId = projectId.trim()
        val database = db
        if (database == null) {
            return inMemorySignal.map {
                synchronized(inMemorySnapshotsByProject) {
                    inMemorySnapshotsByProject[trimmedId].orEmpty().toList()
                }
            }
        }
        return database.projectSnapshotDao().getSnapshotsForProject(trimmedId).map { entities ->
            entities
                .filterNot { isDirectorStudioPayload(it.stateJson) }
                .map { it.toVersionSnapshot() }
        }
    }

    suspend fun getSnapshotsForProject(projectId: String): SnapshotResult<List<VersionSnapshot>> =
        withContext(Dispatchers.IO) {
            val trimmedId = projectId.trim()
            if (trimmedId.isBlank()) {
                return@withContext SnapshotResult.Error(
                    SnapshotErrorReason.INVALID_DATA,
                    "Project ID cannot be blank."
                )
            }
            val database = db
            if (database == null) {
                val items = synchronized(inMemorySnapshotsByProject) {
                    inMemorySnapshotsByProject[trimmedId].orEmpty().toList()
                }
                return@withContext SnapshotResult.Success(items)
            }
            try {
                val entities = database.projectSnapshotDao().getSnapshotsForProjectOnce(trimmedId)
                    .filterNot { isDirectorStudioPayload(it.stateJson) }
                SnapshotResult.Success(entities.map { it.toVersionSnapshot() })
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load snapshots for '$trimmedId'", e)
                SnapshotResult.Error(
                    SnapshotErrorReason.DATABASE_ERROR,
                    "Failed to load version snapshots: ${e.message ?: "Unknown error"}",
                    e
                )
            }
        }

    suspend fun getSnapshotById(snapshotId: String): SnapshotResult<VersionSnapshot> =
        withContext(Dispatchers.IO) {
            val trimmedId = snapshotId.trim()
            if (trimmedId.isBlank()) {
                return@withContext SnapshotResult.Error(
                    SnapshotErrorReason.INVALID_DATA,
                    "Snapshot ID cannot be blank."
                )
            }
            val database = db
            if (database == null) {
                val found = synchronized(inMemorySnapshotsByProject) {
                    inMemorySnapshotsByProject.values.flatten().firstOrNull { it.id == trimmedId }
                }
                return@withContext if (found != null) {
                    SnapshotResult.Success(found)
                } else {
                    SnapshotResult.Error(SnapshotErrorReason.NOT_FOUND, "Snapshot '$trimmedId' not found.")
                }
            }
            try {
                val entity = database.projectSnapshotDao().getSnapshotById(trimmedId)
                    ?: return@withContext SnapshotResult.Error(
                        SnapshotErrorReason.NOT_FOUND,
                        "Snapshot '$trimmedId' not found."
                    )
                SnapshotResult.Success(entity.toVersionSnapshot())
            } catch (e: Exception) {
                Log.e(TAG, "Failed to get snapshot '$trimmedId'", e)
                SnapshotResult.Error(
                    SnapshotErrorReason.DATABASE_ERROR,
                    "Failed to load snapshot: ${e.message ?: "Unknown error"}",
                    e
                )
            }
        }

    /**
     * Creates an automated snapshot before major regeneration workflows.
     */
    suspend fun createAutoSnapshot(
        project: TextToVideoProject,
        reason: String = "Pre-Regeneration Backup",
        maxRetention: Int = maxSnapshotsPerProject
    ): SnapshotResult<VersionSnapshot> {
        val existingCount = when (val listRes = getSnapshotsForProject(project.id)) {
            is SnapshotResult.Success -> listRes.data.size
            is SnapshotResult.Error -> 0
        }
        val cleanReason = reason.trim().ifBlank { "Pre-Regeneration Backup" }
        val versionName = "V${existingCount + 1} ($cleanReason)"
        val notes = "Auto-saved snapshot with ${project.scenes.size} scenes"
        return saveNamedVersion(project, versionName, notes, maxRetention)
    }

    /**
     * Serializes the full [TextToVideoProject] and persists a named version checkpoint.
     */
    suspend fun saveNamedVersion(
        project: TextToVideoProject,
        name: String,
        notes: String = "",
        maxRetention: Int = maxSnapshotsPerProject
    ): SnapshotResult<VersionSnapshot> = withContext(Dispatchers.IO) {
        val trimmedProjectId = project.id.trim()
        if (trimmedProjectId.isBlank()) {
            return@withContext SnapshotResult.Error(
                SnapshotErrorReason.INVALID_DATA,
                "Project ID cannot be blank when saving a snapshot."
            )
        }

        val normalizedProject = sanitizeTtvProject(
            project.copy(
                id = trimmedProjectId,
                title = project.title.ifBlank { "Untitled AI Video" }
            )
        )
        val serializedJson = try {
            gson.toJson(normalizedProject)
        } catch (e: Exception) {
            return@withContext SnapshotResult.Error(
                SnapshotErrorReason.CORRUPT_JSON,
                "Failed to serialize Text-to-Video project: ${e.message ?: "Unknown error"}",
                e
            )
        }

        val roundTripCheck = parseAndValidateTtvProjectJson(serializedJson)
        if (roundTripCheck is SnapshotResult.Error) {
            return@withContext roundTripCheck
        }

        val safeName = name.trim().ifBlank { "Checkpoint" }
        val safeNotes = notes.trim().ifBlank { "Saved checkpoint (${normalizedProject.scenes.size} scenes)" }
        val now = System.currentTimeMillis()
        val snapshot = VersionSnapshot(
            id = UUID.randomUUID().toString(),
            versionName = safeName,
            timestamp = now,
            notes = safeNotes,
            sceneCount = normalizedProject.scenes.size,
            projectJson = serializedJson
        )

        val database = db
        if (database == null) {
            synchronized(inMemorySnapshotsByProject) {
                val list = inMemorySnapshotsByProject.getOrPut(trimmedProjectId) { mutableListOf() }
                list.add(0, snapshot)
                pruneInMemoryList(list, maxRetention)
                inMemorySignal.value = inMemorySignal.value + 1L
            }
            return@withContext SnapshotResult.Success(snapshot)
        }

        try {
            val dao = database.projectSnapshotDao()
            database.withTransaction {
                dao.insertSnapshot(
                    ProjectSnapshotEntity(
                        id = snapshot.id,
                        projectId = trimmedProjectId,
                        title = snapshot.versionName,
                        description = snapshot.notes,
                        timestampMs = snapshot.timestamp,
                        sceneCount = snapshot.sceneCount,
                        stateJson = snapshot.projectJson
                    )
                )
                pruneProjectSnapshotsInTransaction(database, trimmedProjectId, maxRetention)
            }
            SnapshotResult.Success(snapshot)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save version snapshot for '$trimmedProjectId'", e)
            SnapshotResult.Error(
                SnapshotErrorReason.DATABASE_ERROR,
                "Failed to save version snapshot: ${e.message ?: "Unknown error"}",
                e
            )
        }
    }

    suspend fun renameSnapshot(snapshotId: String, newName: String): SnapshotResult<Unit> =
        withContext(Dispatchers.IO) {
            val trimmedId = snapshotId.trim()
            val trimmedName = newName.trim()
            if (trimmedId.isBlank() || trimmedName.isBlank()) {
                return@withContext SnapshotResult.Error(
                    SnapshotErrorReason.INVALID_DATA,
                    "Snapshot ID and new name cannot be blank."
                )
            }
            val database = db
            if (database == null) {
                synchronized(inMemorySnapshotsByProject) {
                    var updated = false
                    inMemorySnapshotsByProject.values.forEach { list ->
                        val idx = list.indexOfFirst { it.id == trimmedId }
                        if (idx >= 0) {
                            list[idx] = list[idx].copy(versionName = trimmedName)
                            updated = true
                        }
                    }
                    if (!updated) {
                        return@withContext SnapshotResult.Error(
                            SnapshotErrorReason.NOT_FOUND,
                            "Snapshot '$trimmedId' not found."
                        )
                    }
                    inMemorySignal.value = inMemorySignal.value + 1L
                }
                return@withContext SnapshotResult.Success(Unit)
            }
            try {
                val existing = database.projectSnapshotDao().getSnapshotById(trimmedId)
                    ?: return@withContext SnapshotResult.Error(
                        SnapshotErrorReason.NOT_FOUND,
                        "Snapshot '$trimmedId' not found."
                    )
                database.projectSnapshotDao().renameSnapshot(existing.id, trimmedName)
                SnapshotResult.Success(Unit)
            } catch (e: Exception) {
                SnapshotResult.Error(
                    SnapshotErrorReason.DATABASE_ERROR,
                    "Failed to rename snapshot: ${e.message ?: "Unknown error"}",
                    e
                )
            }
        }

    suspend fun deleteSnapshot(snapshotId: String): SnapshotResult<Unit> =
        withContext(Dispatchers.IO) {
            val trimmedId = snapshotId.trim()
            if (trimmedId.isBlank()) {
                return@withContext SnapshotResult.Error(
                    SnapshotErrorReason.INVALID_DATA,
                    "Snapshot ID cannot be blank."
                )
            }
            val database = db
            if (database == null) {
                synchronized(inMemorySnapshotsByProject) {
                    inMemorySnapshotsByProject.values.forEach { list ->
                        list.removeAll { it.id == trimmedId }
                    }
                    inMemorySignal.value = inMemorySignal.value + 1L
                }
                return@withContext SnapshotResult.Success(Unit)
            }
            try {
                database.projectSnapshotDao().deleteSnapshotById(trimmedId)
                SnapshotResult.Success(Unit)
            } catch (e: Exception) {
                SnapshotResult.Error(
                    SnapshotErrorReason.DATABASE_ERROR,
                    "Failed to delete snapshot: ${e.message ?: "Unknown error"}",
                    e
                )
            }
        }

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
        val database = db
        if (database == null) {
            val removed = synchronized(inMemorySnapshotsByProject) {
                val list = inMemorySnapshotsByProject[trimmedId] ?: return@withContext SnapshotResult.Success(0)
                val count = pruneInMemoryList(list, maxRetention)
                if (count > 0) inMemorySignal.value = inMemorySignal.value + 1L
                count
            }
            return@withContext SnapshotResult.Success(removed)
        }
        try {
            val removed = database.withTransaction {
                pruneProjectSnapshotsInTransaction(database, trimmedId, maxRetention)
            }
            SnapshotResult.Success(removed)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to prune snapshots for '$trimmedId'", e)
            SnapshotResult.Error(
                SnapshotErrorReason.DATABASE_ERROR,
                "Failed to prune snapshots: ${e.message ?: "Unknown error"}",
                e
            )
        }
    }

    /**
     * Loads a snapshot by ID from Room (or in-memory store), validates its payload,
     * and returns the complete restored [TextToVideoProject] without mutating any active state on failure.
     */
    suspend fun restoreSnapshotById(snapshotId: String): SnapshotResult<TextToVideoProject> =
        withContext(Dispatchers.IO) {
            when (val lookup = getSnapshotById(snapshotId)) {
                is SnapshotResult.Error -> lookup
                is SnapshotResult.Success -> restoreSnapshot(lookup.data)
            }
        }

    /**
     * Safely validates and deserializes [snapshot.projectJson] into the complete [TextToVideoProject].
     * Never fabricates a blank project on failure.
     */
    fun restoreSnapshot(snapshot: VersionSnapshot): SnapshotResult<TextToVideoProject> {
        return parseAndValidateTtvProjectJson(snapshot.projectJson)
    }

    /**
     * Validates raw serialized JSON and deserializes a complete, null-safe [TextToVideoProject].
     */
    fun parseAndValidateTtvProjectJson(rawJson: String): SnapshotResult<TextToVideoProject> {
        val objResult = ProjectSnapshotManager.parseNonEmptySnapshotObject(rawJson, maxSnapshotJsonBytes)
        val obj = when (objResult) {
            is SnapshotResult.Success -> objResult.data
            is SnapshotResult.Error -> return objResult
        }

        if (isDirectorStudioObject(obj)) {
            return SnapshotResult.Error(
                SnapshotErrorReason.INCOMPATIBLE_SCHEMA,
                "Snapshot belongs to AI Director Studio and cannot be restored as a Text-to-Video project."
            )
        }

        if (!obj.get("id").isValidString(allowEmpty = false)) {
            return SnapshotResult.Error(
                SnapshotErrorReason.INVALID_DATA,
                "Snapshot is missing a valid project id."
            )
        }

        val scenesEl = obj.get("scenes")
        if (scenesEl == null || !scenesEl.isJsonArray) {
            return SnapshotResult.Error(
                SnapshotErrorReason.INCOMPATIBLE_SCHEMA,
                "Snapshot is missing a valid scenes array."
            )
        }

        val stringFields = listOf("title", "rawPrompt", "resolution", "captionStyle", "statusMessage", "timelineDataJson")
        for (field in stringFields) {
            val el = obj.get(field)
            if (el != null && !el.isJsonNull && !el.isValidString(allowEmpty = true)) {
                return SnapshotResult.Error(
                    SnapshotErrorReason.CORRUPT_JSON,
                    "Snapshot field '$field' must be a string."
                )
            }
        }

        val enumChecks = listOf<Pair<String, (String) -> Boolean>>(
            "promptCategory" to { v -> VideoPromptCategory.values().any { it.name == v } },
            "visualStyle" to { v -> VideoVisualStyle.values().any { it.name == v } },
            "aspectRatio" to { v -> TtvAspectRatio.values().any { it.name == v } },
            "status" to { v -> TtvProjectStatus.values().any { it.name == v } }
        )
        for ((field, isValidEnum) in enumChecks) {
            val el = obj.get(field)
            if (el != null && !el.isJsonNull) {
                if (!el.isValidString(allowEmpty = false) || !isValidEnum(el.asString)) {
                    return SnapshotResult.Error(
                        SnapshotErrorReason.INCOMPATIBLE_SCHEMA,
                        "Snapshot contains unsupported '$field' value."
                    )
                }
            }
        }

        val fpsEl = obj.get("fps")
        if (fpsEl != null && !fpsEl.isJsonNull) {
            if (!fpsEl.isValidNonNegativeNumber() || runCatching { fpsEl.asInt <= 0 }.getOrDefault(true)) {
                return SnapshotResult.Error(
                    SnapshotErrorReason.INVALID_DATA,
                    "Snapshot fps must be a positive integer."
                )
            }
        }

        for (tsField in listOf("createdAt", "updatedAt")) {
            val el = obj.get(tsField)
            if (el != null && !el.isJsonNull && !el.isValidNonNegativeNumber()) {
                return SnapshotResult.Error(
                    SnapshotErrorReason.INVALID_DATA,
                    "Snapshot timestamp '$tsField' is invalid."
                )
            }
        }

        val charactersEl = obj.get("characters")
        if (charactersEl != null && !charactersEl.isJsonNull && !charactersEl.isJsonArray) {
            return SnapshotResult.Error(SnapshotErrorReason.CORRUPT_JSON, "Snapshot characters field must be an array.")
        }
        val voiceEl = obj.get("voiceProfile")
        if (voiceEl != null && !voiceEl.isJsonNull && !voiceEl.isJsonObject) {
            return SnapshotResult.Error(SnapshotErrorReason.CORRUPT_JSON, "Snapshot voiceProfile field must be an object.")
        }
        val musicEl = obj.get("musicConfig")
        if (musicEl != null && !musicEl.isJsonNull && !musicEl.isJsonObject) {
            return SnapshotResult.Error(SnapshotErrorReason.CORRUPT_JSON, "Snapshot musicConfig field must be an object.")
        }

        scenesEl.asJsonArray.forEachIndexed { idx, sceneEl ->
            if (!sceneEl.isJsonObject) {
                return SnapshotResult.Error(
                    SnapshotErrorReason.CORRUPT_JSON,
                    "Scene at index $idx is not a valid object."
                )
            }
            val sceneObj = sceneEl.asJsonObject
            if (!sceneObj.get("id").isValidString(allowEmpty = false)) {
                return SnapshotResult.Error(
                    SnapshotErrorReason.INVALID_DATA,
                    "Scene at index $idx is missing a valid id."
                )
            }
            val camEl = sceneObj.get("cameraDirection")
            if (camEl != null && !camEl.isJsonNull) {
                if (!camEl.isValidString(allowEmpty = false) || CameraDirectionType.values().none { it.name == camEl.asString }) {
                    return SnapshotResult.Error(
                        SnapshotErrorReason.INCOMPATIBLE_SCHEMA,
                        "Scene at index $idx has unsupported cameraDirection."
                    )
                }
            }
            val mediaTypeEl = sceneObj.get("mediaSourceType")
            if (mediaTypeEl != null && !mediaTypeEl.isJsonNull) {
                if (!mediaTypeEl.isValidString(allowEmpty = false) || MediaSourceType.values().none { it.name == mediaTypeEl.asString }) {
                    return SnapshotResult.Error(
                        SnapshotErrorReason.INCOMPATIBLE_SCHEMA,
                        "Scene at index $idx has unsupported mediaSourceType."
                    )
                }
            }
        }

        return try {
            val parsed = gson.fromJson(obj, TextToVideoProject::class.java)
                ?: return SnapshotResult.Error(
                    SnapshotErrorReason.CORRUPT_JSON,
                    "Snapshot deserialization returned null."
                )
            val sanitized = sanitizeTtvProject(parsed)
            if (sanitized.id.isBlank()) {
                return SnapshotResult.Error(SnapshotErrorReason.INVALID_DATA, "Restored project ID is blank.")
            }
            SnapshotResult.Success(sanitized)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to deserialize TTV snapshot JSON: ${e.message}")
            SnapshotResult.Error(
                SnapshotErrorReason.CORRUPT_JSON,
                "Snapshot data is corrupted.",
                e
            )
        }
    }

    private suspend fun pruneProjectSnapshotsInTransaction(
        database: AppDatabase,
        projectId: String,
        maxRetention: Int
    ): Int {
        val dao = database.projectSnapshotDao()
        val boundedRetention = maxRetention.coerceAtLeast(1)
        val ordered = dao.getSnapshotsForProjectOnce(projectId)
            .filterNot { isDirectorStudioPayload(it.stateJson) }
        if (ordered.size <= boundedRetention) return 0

        val latestValidId = ordered.firstOrNull {
            parseAndValidateTtvProjectJson(it.stateJson) is SnapshotResult.Success
        }?.id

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
            dao.deleteSnapshotsByIds(idsToDelete)
        }
        return idsToDelete.size
    }

    private fun pruneInMemoryList(list: MutableList<VersionSnapshot>, maxRetention: Int): Int {
        val boundedRetention = maxRetention.coerceAtLeast(1)
        if (list.size <= boundedRetention) return 0
        val latestValidId = list.firstOrNull {
            parseAndValidateTtvProjectJson(it.projectJson) is SnapshotResult.Success
        }?.id
        val keepIds = LinkedHashSet<String>(boundedRetention + 1)
        if (latestValidId != null) keepIds.add(latestValidId)
        for (snap in list) {
            if (keepIds.size >= boundedRetention) break
            keepIds.add(snap.id)
        }
        val before = list.size
        list.removeAll { it.id !in keepIds && it.id != latestValidId }
        return before - list.size
    }

    @Suppress("UNNECESSARY_ELVIS", "USELESS_ELVIS")
    private fun sanitizeTtvProject(raw: TextToVideoProject): TextToVideoProject {
        val safeVoice = (raw.voiceProfile ?: TtvVoiceProfile()).let { v ->
            v.copy(
                voiceId = v.voiceId ?: "voice_en_m_cinematic",
                name = v.name ?: "Marcus (Deep Cinematic)",
                language = v.language ?: "English (US)",
                gender = v.gender ?: "Male",
                accent = v.accent ?: "American",
                speed = if (v.speed.isFinite() && v.speed > 0f) v.speed else 1.0f,
                pitch = if (v.pitch.isFinite() && v.pitch > 0f) v.pitch else 1.0f,
                emotion = v.emotion ?: "Inspiring & Confident",
                pausesMs = v.pausesMs.coerceAtLeast(0L)
            )
        }
        val safeMusic = (raw.musicConfig ?: TtvMusicConfig()).let { m ->
            m.copy(
                mood = m.mood ?: "Cinematic Inspiration",
                genre = m.genre ?: "Hybrid Orchestral",
                volume = if (m.volume.isFinite()) m.volume.coerceIn(0f, 1f) else 0.35f,
                fadeInMs = m.fadeInMs.coerceAtLeast(0L),
                fadeOutMs = m.fadeOutMs.coerceAtLeast(0L)
            )
        }
        val safeCharacters = (raw.characters ?: emptyList()).filterNotNull().map { ch ->
            ch.copy(
                id = ch.id ?: UUID.randomUUID().toString(),
                name = ch.name ?: "Character",
                age = ch.age ?: "20s",
                gender = ch.gender ?: "Male",
                appearance = ch.appearance ?: "",
                clothes = ch.clothes ?: "",
                hair = ch.hair ?: "",
                skinTone = ch.skinTone ?: "",
                personality = ch.personality ?: "",
                voiceProfileId = ch.voiceProfileId ?: "voice_en_m_cinematic",
                referenceImageUri = ch.referenceImageUri ?: "",
                bodyDescription = ch.bodyDescription ?: "",
                referenceAssets = (ch.referenceAssets ?: emptyList()).filterNotNull(),
                characterPrompt = ch.characterPrompt ?: ""
            )
        }
        val safeScenes = (raw.scenes ?: emptyList()).filterNotNull().mapIndexed { index, sc ->
            val safeNum = if (sc.sceneNumber > 0) sc.sceneNumber else index + 1
            sc.copy(
                id = (sc.id ?: UUID.randomUUID().toString()).ifBlank { UUID.randomUUID().toString() },
                sceneNumber = safeNum,
                durationSeconds = if (sc.durationSeconds.isFinite() && sc.durationSeconds > 0f) sc.durationSeconds else 4.0f,
                title = sc.title ?: "Scene $safeNum",
                visualDescription = sc.visualDescription ?: "",
                narrationText = sc.narrationText ?: "",
                cameraDirection = sc.cameraDirection ?: CameraDirectionType.DOLLY_IN,
                transitionSuggestion = sc.transitionSuggestion ?: "Cross Dissolve",
                musicMood = sc.musicMood ?: "Cinematic Inspiration",
                sfxSuggestion = sc.sfxSuggestion ?: "Subtle Ambience",
                imagePrompt = sc.imagePrompt ?: "",
                videoPrompt = sc.videoPrompt ?: "",
                negativePrompt = sc.negativePrompt ?: "",
                lighting = sc.lighting ?: "",
                environment = sc.environment ?: "",
                characterInfo = sc.characterInfo ?: "",
                styleName = sc.styleName ?: "Cinematic 35mm",
                voiceSettings = sc.voiceSettings ?: "Natural 1.0x, High Clarity",
                mediaLabel = sc.mediaLabel ?: "AI Image + Motion Video",
                mediaSourceType = sc.mediaSourceType ?: MediaSourceType.AI_IMAGE_MOTION,
                providerInfo = sc.providerInfo ?: "VisionCut Motion Engine (Ken Burns)",
                generatedMediaUri = sc.generatedMediaUri ?: "",
                generatedVoiceUri = sc.generatedVoiceUri ?: "",
                dialogue = sc.dialogue ?: "",
                motion = sc.motion ?: "Natural subject movement",
                locationName = sc.locationName ?: "",
                characterName = sc.characterName ?: "",
                cameraLens = sc.cameraLens ?: "35mm",
                cameraSpeed = sc.cameraSpeed ?: "Slow",
                cameraShotType = sc.cameraShotType ?: "Medium Shot",
                transitionType = sc.transitionType ?: "Cross Dissolve",
                audioTrackInfo = sc.audioTrackInfo ?: "Narration + Ambient FX",
                colorGrade = sc.colorGrade ?: "Cinematic Kodachrome",
                lensChoice = sc.lensChoice ?: "35mm",
                previousMediaUri = sc.previousMediaUri ?: "",
                pendingAlternativeOptions = (sc.pendingAlternativeOptions ?: emptyList()).filterNotNull()
            )
        }
        return raw.copy(
            id = (raw.id ?: "").trim(),
            title = (raw.title ?: "Untitled AI Video").ifBlank { "Untitled AI Video" },
            rawPrompt = raw.rawPrompt ?: "",
            promptCategory = raw.promptCategory ?: VideoPromptCategory.SHORT_PROMPT,
            visualStyle = raw.visualStyle ?: VideoVisualStyle.CINEMATIC,
            aspectRatio = raw.aspectRatio ?: TtvAspectRatio.PORTRAIT_9_16,
            resolution = raw.resolution ?: "1080p Full HD",
            fps = if (raw.fps > 0) raw.fps else 30,
            scenes = safeScenes,
            characters = safeCharacters,
            voiceProfile = safeVoice,
            musicConfig = safeMusic,
            captionStyle = raw.captionStyle ?: "Bold Kinetic Neon",
            status = raw.status ?: TtvProjectStatus.DRAFT,
            progressPercent = raw.progressPercent.coerceIn(0, 100),
            statusMessage = raw.statusMessage ?: "Ready to start",
            timelineDataJson = raw.timelineDataJson ?: "",
            createdAt = raw.createdAt.coerceAtLeast(0L),
            updatedAt = raw.updatedAt.coerceAtLeast(0L)
        )
    }

    private fun ProjectSnapshotEntity.toVersionSnapshot() = VersionSnapshot(
        id = id,
        versionName = title,
        timestamp = timestampMs,
        notes = description,
        sceneCount = sceneCount,
        projectJson = stateJson
    )

    private fun isDirectorStudioPayload(rawJson: String): Boolean {
        if (rawJson.isBlank()) return false
        val el = runCatching { JsonParser.parseString(rawJson) }.getOrNull() ?: return false
        return el.isJsonObject && isDirectorStudioObject(el.asJsonObject)
    }

    private fun isDirectorStudioObject(obj: JsonObject): Boolean {
        return obj.has("brief") && obj.has("storyboardPlan") && !obj.has("scenes")
    }

    private fun JsonElement?.isValidString(allowEmpty: Boolean = true): Boolean {
        if (this == null || !isJsonPrimitive || !asJsonPrimitive.isString) return false
        return allowEmpty || asString.isNotBlank()
    }

    private fun JsonElement?.isValidNonNegativeNumber(): Boolean {
        if (this == null || !isJsonPrimitive || !asJsonPrimitive.isNumber) return false
        return runCatching { asDouble >= 0.0 && asDouble.isFinite() }.getOrDefault(false)
    }

    companion object {
        private const val TAG = "TextToVideoVersionMgr"
    }
}
