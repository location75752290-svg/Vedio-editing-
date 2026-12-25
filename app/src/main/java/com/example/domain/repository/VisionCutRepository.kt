package com.example.domain.repository

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.example.domain.db.AppDatabase
import com.example.domain.db.ExportHistoryEntity
import com.example.domain.db.MediaItemEntity
import com.example.domain.db.ProjectEntity
import com.example.domain.db.TextToVideoProjectEntity
import com.example.domain.model.AutosaveDraftEnvelope
import com.example.domain.model.AutosaveEditorType
import com.example.domain.model.BasicEditorAutosaveState
import com.example.domain.model.BasicEditorProjectLoadResult
import com.example.domain.model.BasicTimelineProject
import com.example.domain.model.ExportRecord
import com.example.domain.model.RecoverableBasicEditorDraft
import com.example.domain.model.RecoverableTimelineDraft
import com.example.domain.model.RecoverableTtvDraft
import com.example.domain.model.RecoverableVideoEditorDraft
import com.example.domain.model.SerializableTimelineClip
import com.example.domain.model.SharePlatform
import com.example.domain.model.TextToVideoProject
import com.example.domain.model.TimelineEditorAutosaveState
import com.example.domain.model.TimelineProjectLoadResult
import com.example.domain.model.TtvProjectLoadWithRecoveryResult
import com.example.domain.model.TtvProjectStatus
import com.example.domain.model.VideoEditorAutosaveState
import com.example.domain.model.VisionCutProjectData
import com.example.engine.MediaUriManager
import com.example.engine.ProjectFileManager
import com.example.engine.TextToVideoAssetCache
import com.example.engine.VcpLoadResult
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class ProjectSourceType {
    VCP_FILE,
    ROOM_PROJECT,
    TEXT_TO_VIDEO
}

sealed class RepositoryResult<out T> {
    data class Success<T>(val data: T) : RepositoryResult<T>()
    data class Error(val message: String, val cause: Throwable? = null) : RepositoryResult<Nothing>()
}

data class UnifiedProjectRecord(
    val id: String,
    val title: String,
    val primarySource: ProjectSourceType,
    val sources: Set<ProjectSourceType>,
    val lastModifiedMs: Long,
    val durationMs: Long,
    val thumbnailPath: String,
    val videoUri: String,
    val filePath: String,
    val sceneCount: Int,
    val isAutoSavedDraft: Boolean,
    val vcpProject: VisionCutProjectData? = null,
    val roomProject: ProjectEntity? = null,
    val textToVideoEntity: TextToVideoProjectEntity? = null
)

open class VisionCutRepository(context: Context) {

    private val appContext = context.applicationContext
    private val db = AppDatabase.getDatabase(appContext)
    private val gson: Gson = GsonBuilder().serializeNulls().create()

    private val projectDao = db.projectDao()
    private val exportHistoryDao = db.exportHistoryDao()
    private val mediaDao = db.mediaDao()
    private val textToVideoDao = db.textToVideoDao()
    private val videoGenerationJobDao = db.videoGenerationJobDao()
    private val projectSnapshotDao = db.projectSnapshotDao()
    private val directorProjectDao = db.directorProjectDao()
    private val productionShotDao = db.productionShotDao()
    private val productionTakeDao = db.productionTakeDao()
    private val environmentProfileDao = db.environmentProfileDao()
    private val directorNoteDao = db.directorNoteDao()
    private val finalCutReviewDao = db.finalCutReviewDao()
    private val finalCutVariantDao = db.finalCutVariantDao()
    private val finalCutOperationDao = db.finalCutOperationDao()
    private val finalProductionReportDao = db.finalProductionReportDao()

    private val vcpRefreshSignal = MutableStateFlow(0L)

    val projectsFlow: Flow<List<ProjectEntity>> = projectDao.getAllProjects()
    val textToVideoProjectsFlow: Flow<List<TextToVideoProjectEntity>> = textToVideoDao.getAllProjects()
    val mediaItemsFlow: Flow<List<MediaItemEntity>> = mediaDao.getAllMediaItems()

    val exportHistoryFlow: Flow<List<ExportRecord>> = exportHistoryDao.getExportHistory().map { list ->
        list.map { entity ->
            val platform = SharePlatform.values().find { it.id == entity.platformId } ?: SharePlatform.GALLERY
            ExportRecord(
                id = entity.id,
                timestampMs = entity.timestampMs,
                title = entity.title,
                platform = platform,
                resolution = entity.resolution,
                framerate = entity.framerate,
                durationSeconds = entity.durationSeconds,
                fileSizeMb = entity.fileSizeMb,
                fileUri = entity.fileUri
            )
        }
    }

    /**
     * Triggers re-evaluation of [observeAllProjects] after external .vcp file mutations.
     */
    fun notifyProjectsChanged() {
        vcpRefreshSignal.value = vcpRefreshSignal.value + 1L
    }

    /**
     * Live unified stream combining .vcp files, Room projects, and Room text_to_video_projects
     * without seeding demo projects when empty or scanning .vcp directories on every Room tick.
     */
    fun observeAllProjects(includeAutoSavedDrafts: Boolean = false): Flow<List<UnifiedProjectRecord>> {
        val vcpProjectsFlow = vcpRefreshSignal
            .map { ProjectFileManager.listSavedProjects(appContext) }
            .flowOn(Dispatchers.IO)

        return combine(
            projectDao.getAllProjects(),
            textToVideoDao.getAllProjects(),
            vcpProjectsFlow
        ) { roomProjects, ttvEntities, vcpProjects ->
            mergeProjectSources(
                vcpProjects = vcpProjects,
                roomProjects = roomProjects,
                ttvEntities = ttvEntities,
                includeAutoSavedDrafts = includeAutoSavedDrafts
            )
        }.flowOn(Dispatchers.IO)
    }

    /**
     * Lists saved .vcp project files strictly from disk (never seeds demo projects automatically).
     */
    suspend fun listVcpProjects(): RepositoryResult<List<VisionCutProjectData>> = withContext(Dispatchers.IO) {
        try {
            RepositoryResult.Success(ProjectFileManager.listSavedProjects(appContext))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to list .vcp projects", e)
            RepositoryResult.Error("Failed to list saved .vcp projects: ${e.message ?: "Unknown error"}", e)
        }
    }

    /**
     * Lists unified, deduplicated project records across .vcp files, Room `projects`,
     * and Room `text_to_video_projects`. Never triggers automatic demo seeding.
     */
    suspend fun listAllProjects(includeAutoSavedDrafts: Boolean = false): RepositoryResult<List<UnifiedProjectRecord>> =
        withContext(Dispatchers.IO) {
            try {
                val vcpProjects = ProjectFileManager.listSavedProjects(appContext)
                val roomProjects = projectDao.getAllProjects().first()
                val ttvEntities = textToVideoDao.getAllProjects().first()
                val merged = mergeProjectSources(
                    vcpProjects = vcpProjects,
                    roomProjects = roomProjects,
                    ttvEntities = ttvEntities,
                    includeAutoSavedDrafts = includeAutoSavedDrafts
                )
                RepositoryResult.Success(merged)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to list unified projects", e)
                RepositoryResult.Error("Failed to load projects: ${e.message ?: "Unknown error"}", e)
            }
        }

    /**
     * Looks up a project by its stable ID across .vcp files, Room `projects`, and Room `text_to_video_projects`.
     */
    suspend fun getProjectById(id: String): RepositoryResult<UnifiedProjectRecord?> = withContext(Dispatchers.IO) {
        val trimmedId = id.trim()
        if (trimmedId.isBlank()) {
            return@withContext RepositoryResult.Error("Project ID cannot be blank.")
        }
        try {
            val matchingVcp = ProjectFileManager.findProjectFilesById(appContext, trimmedId)
                .mapNotNull { file ->
                    ProjectFileManager.loadProjectFromFile(file)?.copy(
                        filePath = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                    )
                }
                .maxByOrNull { it.lastModifiedMs }
            val roomEntity = projectDao.getProjectById(trimmedId)
            val ttvEntity = textToVideoDao.getProjectById(trimmedId)

            if (matchingVcp == null && roomEntity == null && ttvEntity == null) {
                return@withContext RepositoryResult.Success(null)
            }

            val merged = mergeSingleProject(
                id = trimmedId,
                vcp = matchingVcp,
                room = roomEntity,
                ttv = ttvEntity
            )
            RepositoryResult.Success(merged)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get project by id '$trimmedId'", e)
            RepositoryResult.Error("Failed to look up project '$trimmedId': ${e.message ?: "Unknown error"}", e)
        }
    }

    /**
     * Atomically saves a .vcp project file and optionally mirrors summary metadata into Room `projects`
     * using the exact same project ID so no duplicate records are introduced.
     */
    suspend fun saveVcpProject(
        project: VisionCutProjectData,
        syncToRoom: Boolean = true
    ): RepositoryResult<VisionCutProjectData> = withContext(Dispatchers.IO) {
        try {
            val savedFile = ProjectFileManager.saveProject(appContext, project)
            val canonicalPath = runCatching { savedFile.canonicalPath }.getOrDefault(savedFile.absolutePath)
            val savedData = ProjectFileManager.loadProjectFromFile(savedFile)?.copy(filePath = canonicalPath)
                ?: project.copy(filePath = canonicalPath)

            projectLock(savedData.id).withLock {
                db.withTransaction {
                    if (syncToRoom) {
                        val existingRoom = projectDao.getProjectById(savedData.id)
                        val durationSec = when {
                            savedData.projectDuration > 0f -> savedData.projectDuration
                            savedData.videoDurationMs > 0L -> savedData.videoDurationMs / 1000f
                            else -> existingRoom?.durationSeconds ?: 0f
                        }
                        val mirroredEntity = ProjectEntity(
                            id = savedData.id,
                            title = savedData.name,
                            durationSeconds = durationSec,
                            lastModifiedMs = savedData.lastModifiedMs,
                            thumbnailResId = existingRoom?.thumbnailResId ?: 0,
                            thumbnailUri = savedData.thumbnailPath.ifBlank { existingRoom?.thumbnailUri.orEmpty() },
                            isAutoSavedDraft = false,
                            clipsDataJson = existingRoom?.clipsDataJson.orEmpty()
                        )
                        projectDao.insertProject(mirroredEntity)
                    }
                    projectDao.deleteAutoSavedDraftById(
                        autosaveDraftRowId(AutosaveEditorType.VIDEO_EDITOR, savedData.id)
                    )
                }
            }

            notifyProjectsChanged()
            RepositoryResult.Success(savedData)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save .vcp project '${project.id}'", e)
            RepositoryResult.Error("Failed to save project '${project.name}': ${e.message ?: "Unknown error"}", e)
        }
    }

    /**
     * Synchronizes a TextToVideoProject into `text_to_video_projects` using its stable project ID
     * inside a per-project lock and Room transaction to avoid concurrent generation/autosave races.
     */
    suspend fun saveTextToVideoProject(
        project: TextToVideoProject,
        clearMatchingAutoDraft: Boolean = false,
        allowSceneClear: Boolean = false
    ): RepositoryResult<TextToVideoProjectEntity> =
        withContext(Dispatchers.IO) {
            val trimmedId = project.id.trim()
            if (trimmedId.isBlank()) {
                return@withContext RepositoryResult.Error("Text-to-Video project ID cannot be blank.")
            }
            try {
                projectLock(trimmedId).withLock {
                    val now = System.currentTimeMillis()
                    var preservedExisting: TextToVideoProjectEntity? = null
                    val savedEntity = db.withTransaction {
                        val existing = textToVideoDao.getProjectById(trimmedId)
                        if (existing != null) {
                            val existingParsed = parseTextToVideoProjectOrNull(existing)
                            val wouldClobberScenesWithStaleWrite =
                                existingParsed != null &&
                                    existingParsed.scenes.isNotEmpty() &&
                                    project.scenes.isEmpty() &&
                                    !allowSceneClear &&
                                    (project.updatedAt == 0L || existing.lastModifiedMs >= project.updatedAt)
                            if (wouldClobberScenesWithStaleWrite) {
                                preservedExisting = existing
                                return@withTransaction existing
                            }
                        }
                        val normalized = project.copy(
                            id = trimmedId,
                            title = project.title.ifBlank { "Untitled AI Video" },
                            updatedAt = maxOf(now, project.updatedAt)
                        )
                        val entity = TextToVideoProjectEntity(
                            id = normalized.id,
                            title = normalized.title,
                            rawPrompt = normalized.rawPrompt,
                            categoryName = normalized.promptCategory.name,
                            visualStyleName = normalized.visualStyle.name,
                            aspectRatioName = normalized.aspectRatio.name,
                            statusName = normalized.status.name,
                            sceneCount = normalized.scenes.size,
                            projectJson = gson.toJson(normalized),
                            lastModifiedMs = normalized.updatedAt
                        )
                        textToVideoDao.insertProject(entity)
                        if (clearMatchingAutoDraft) {
                            projectDao.deleteAutoSavedDraftById(
                                autosaveDraftRowId(AutosaveEditorType.TEXT_TO_VIDEO, trimmedId)
                            )
                        }
                        entity
                    }
                    if (preservedExisting != null) {
                        Log.w(TAG, "Skipped stale TTV write for '$trimmedId' that would overwrite generated scenes.")
                    }
                    RepositoryResult.Success(savedEntity)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to persist Text-to-Video project '${project.id}'", e)
                RepositoryResult.Error("Failed to save Text-to-Video project: ${e.message ?: "Unknown error"}", e)
            }
        }

    /**
     * Loads and deserializes a single TextToVideoProject by ID.
     */
    suspend fun getTextToVideoProjectById(id: String): RepositoryResult<TextToVideoProject?> =
        withContext(Dispatchers.IO) {
            val trimmedId = id.trim()
            if (trimmedId.isBlank()) {
                return@withContext RepositoryResult.Error("Project ID cannot be blank.")
            }
            try {
                val entity = textToVideoDao.getProjectById(trimmedId)
                    ?: return@withContext RepositoryResult.Success(null)
                val parsed = parseTextToVideoProjectOrNull(entity)
                    ?: return@withContext RepositoryResult.Error("Stored Text-to-Video project data is corrupted.")
                RepositoryResult.Success(parsed)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load Text-to-Video project '$trimmedId'", e)
                RepositoryResult.Error("Failed to load Text-to-Video project: ${e.message ?: "Unknown error"}", e)
            }
        }

    /**
     * Returns the newest valid recoverable Text-to-Video session, checking both per-project
     * autosave drafts (including pre-storyboard prompt/title edits) and incomplete saved sessions,
     * never replacing a newer saved project with an older draft.
     */
    suspend fun getLatestRecoverableTextToVideoProject(
        excludeProjectId: String? = null
    ): RepositoryResult<TextToVideoProject?> = withContext(Dispatchers.IO) {
        when (val res = loadTextToVideoProjectWithRecovery(requestedProjectId = null, excludeNewId = excludeProjectId)) {
            is RepositoryResult.Error -> res
            is RepositoryResult.Success -> RepositoryResult.Success(res.data.recoverableDraft?.project)
        }
    }

    /**
     * Renames a project safely while keeping `.vcp` metadata, Room `projects`, `text_to_video_projects`
     * (including `projectJson`), and `director_projects` synchronized under a single stable ID.
     */
    suspend fun renameProject(id: String, newTitle: String): RepositoryResult<UnifiedProjectRecord> =
        withContext(Dispatchers.IO) {
            val trimmedId = id.trim()
            val trimmedTitle = newTitle.trim()
            if (trimmedId.isBlank()) {
                return@withContext RepositoryResult.Error("Project ID cannot be blank.")
            }
            if (trimmedTitle.isBlank()) {
                return@withContext RepositoryResult.Error("Project name cannot be blank.")
            }

            try {
                val matchingVcp = ProjectFileManager.findProjectFilesById(appContext, trimmedId)
                    .mapNotNull { file ->
                        ProjectFileManager.loadProjectFromFile(file)?.copy(
                            filePath = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                        )
                    }
                    .maxByOrNull { it.lastModifiedMs }
                val existingRoom = projectDao.getProjectById(trimmedId)
                val existingTtv = textToVideoDao.getProjectById(trimmedId)
                val existingDirector = directorProjectDao.getDirectorProjectById(trimmedId)

                if (matchingVcp == null && existingRoom == null && existingTtv == null && existingDirector == null) {
                    return@withContext RepositoryResult.Error("Project '$trimmedId' not found.")
                }

                val now = System.currentTimeMillis()

                // Rename .vcp file atomically in place if present
                if (matchingVcp != null) {
                    ProjectFileManager.renameProject(appContext, matchingVcp, trimmedTitle)
                }

                // Synchronize Room tables inside a single transaction
                db.withTransaction {
                    if (existingRoom != null) {
                        projectDao.renameProject(trimmedId, trimmedTitle, now)
                    }
                    if (existingTtv != null) {
                        val parsedTtv = parseTextToVideoProjectOrNull(existingTtv)
                        if (parsedTtv != null) {
                            val updatedJson = gson.toJson(
                                parsedTtv.copy(title = trimmedTitle, updatedAt = now)
                            )
                            textToVideoDao.updateProjectTitleAndJson(trimmedId, trimmedTitle, updatedJson, now)
                        } else {
                            textToVideoDao.renameProject(trimmedId, trimmedTitle, now)
                        }
                    }
                    if (existingDirector != null) {
                        directorProjectDao.renameDirectorProject(trimmedId, trimmedTitle, now)
                    }
                }

                notifyProjectsChanged()
                when (val updatedResult = getProjectById(trimmedId)) {
                    is RepositoryResult.Success -> {
                        val record = updatedResult.data
                        if (record != null) {
                            RepositoryResult.Success(record)
                        } else {
                            RepositoryResult.Error("Renamed project '$trimmedId' could not be reloaded.")
                        }
                    }
                    is RepositoryResult.Error -> updatedResult
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to rename project '$trimmedId'", e)
                RepositoryResult.Error("Failed to rename project: ${e.message ?: "Unknown error"}", e)
            }
        }

    /**
     * Shares a saved .vcp project file using Phase 1.7 canonical-validated FileProvider sharing.
     */
    suspend fun shareProject(id: String): RepositoryResult<Unit> = withContext(Dispatchers.IO) {
        val trimmedId = id.trim()
        if (trimmedId.isBlank()) {
            return@withContext RepositoryResult.Error("Project ID cannot be blank.")
        }
        try {
            val matchingVcp = ProjectFileManager.findProjectFilesById(appContext, trimmedId)
                .mapNotNull { file ->
                    ProjectFileManager.loadProjectFromFile(file)?.copy(
                        filePath = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                    )
                }
                .maxByOrNull { it.lastModifiedMs }
                ?: return@withContext RepositoryResult.Error(
                    "Project file (.vcp) not found for '$trimmedId'. Only saved .vcp files can be shared."
                )

            val shared = ProjectFileManager.shareProjectFile(appContext, matchingVcp)
            if (shared) {
                RepositoryResult.Success(Unit)
            } else {
                RepositoryResult.Error("Unable to share project file '${matchingVcp.name}'.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to share project '$trimmedId'", e)
            RepositoryResult.Error("Failed to share project: ${e.message ?: "Unknown error"}", e)
        }
    }

    /**
     * Safely duplicates a project with a brand-new UUID, fresh timestamps, independent filePath,
     * and independent thumbnailPath. Never overwrites the original project.
     */
    suspend fun duplicateProject(id: String): RepositoryResult<UnifiedProjectRecord> =
        withContext(Dispatchers.IO) {
            val trimmedId = id.trim()
            if (trimmedId.isBlank()) {
                return@withContext RepositoryResult.Error("Project ID cannot be blank.")
            }

            try {
                val matchingVcp = ProjectFileManager.findProjectFilesById(appContext, trimmedId)
                    .mapNotNull { file ->
                        ProjectFileManager.loadProjectFromFile(file)?.copy(
                            filePath = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                        )
                    }
                    .maxByOrNull { it.lastModifiedMs }
                val existingRoom = projectDao.getProjectById(trimmedId)
                val existingTtv = textToVideoDao.getProjectById(trimmedId)

                if (matchingVcp == null && existingRoom == null && existingTtv == null) {
                    return@withContext RepositoryResult.Error("Project '$trimmedId' not found.")
                }

                val now = System.currentTimeMillis()
                val baseTitle = matchingVcp?.name
                    ?: existingTtv?.title
                    ?: existingRoom?.title
                    ?: "Untitled Project"
                val copyTitle = "${baseTitle.ifBlank { "Untitled Project" }} Copy"

                val newId = when {
                    matchingVcp != null -> "vcp_${UUID.randomUUID().toString().take(12)}"
                    existingTtv != null -> "ttv_${UUID.randomUUID().toString().take(12)}"
                    else -> "proj_${UUID.randomUUID().toString().take(12)}"
                }

                val duplicatedVcp = if (matchingVcp != null) {
                    ProjectFileManager.duplicateProject(
                        context = appContext,
                        project = matchingVcp,
                        newId = newId,
                        newName = copyTitle
                    )
                } else null

                db.withTransaction {
                    if (existingRoom != null || duplicatedVcp != null) {
                        val sourceRoom = existingRoom
                        val durationSec = when {
                            duplicatedVcp != null && duplicatedVcp.projectDuration > 0f -> duplicatedVcp.projectDuration
                            duplicatedVcp != null && duplicatedVcp.videoDurationMs > 0L -> duplicatedVcp.videoDurationMs / 1000f
                            sourceRoom != null -> sourceRoom.durationSeconds
                            else -> 0f
                        }
                        if (sourceRoom != null) {
                            projectDao.insertProject(
                                sourceRoom.copy(
                                    id = newId,
                                    title = copyTitle,
                                    durationSeconds = durationSec,
                                    lastModifiedMs = duplicatedVcp?.lastModifiedMs ?: now,
                                    thumbnailUri = duplicatedVcp?.thumbnailPath.orEmpty(),
                                    isAutoSavedDraft = false
                                )
                            )
                        }
                    }

                    if (existingTtv != null) {
                        val parsedTtv = parseTextToVideoProjectOrNull(existingTtv)
                        val updatedJson = if (parsedTtv != null) {
                            gson.toJson(
                                parsedTtv.copy(
                                    id = newId,
                                    title = copyTitle,
                                    createdAt = now,
                                    updatedAt = now
                                )
                            )
                        } else {
                            existingTtv.projectJson
                        }
                        textToVideoDao.insertProject(
                            existingTtv.copy(
                                id = newId,
                                title = copyTitle,
                                projectJson = updatedJson,
                                lastModifiedMs = now
                            )
                        )
                    }
                }

                notifyProjectsChanged()
                when (val created = getProjectById(newId)) {
                    is RepositoryResult.Success -> {
                        val record = created.data
                        if (record != null) {
                            RepositoryResult.Success(record)
                        } else {
                            RepositoryResult.Error("Duplicated project '$newId' could not be loaded.")
                        }
                    }
                    is RepositoryResult.Error -> created
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to duplicate project '$trimmedId'", e)
                RepositoryResult.Error("Failed to duplicate project: ${e.message ?: "Unknown error"}", e)
            }
        }

    /**
     * Safely deletes a project across `.vcp` storage, Room parent + child tables (in a single transaction),
     * TTV asset cache, and app-private copied media ONLY when zero remaining projects reference that media.
     */
    suspend fun deleteProject(id: String): RepositoryResult<Unit> = withContext(Dispatchers.IO) {
        val trimmedId = id.trim()
        if (trimmedId.isBlank()) {
            return@withContext RepositoryResult.Error("Project ID cannot be blank.")
        }

        try {
            val matchingVcpFiles = ProjectFileManager.findProjectFilesById(appContext, trimmedId)
            val matchingVcps = matchingVcpFiles.mapNotNull { file ->
                ProjectFileManager.loadProjectFromFile(file)?.copy(
                    filePath = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                )
            }
            val existingRoom = projectDao.getProjectById(trimmedId)
            val existingTtv = textToVideoDao.getProjectById(trimmedId)
            val existingDirector = directorProjectDao.getDirectorProjectById(trimmedId)

            if (matchingVcps.isEmpty() && existingRoom == null && existingTtv == null && existingDirector == null) {
                return@withContext RepositoryResult.Error("Project '$trimmedId' not found.")
            }

            // Collect candidate copied-media URIs owned by the project being deleted
            val candidateMediaUris = mutableSetOf<String>()
            matchingVcps.forEach { candidateMediaUris.addAll(ProjectFileManager.collectReferencedMediaUris(it)) }
            if (existingTtv != null) {
                candidateMediaUris.addAll(collectTtvEntityMediaUris(existingTtv))
            }
            if (existingRoom != null && existingRoom.thumbnailUri.isNotBlank()) {
                candidateMediaUris.add(existingRoom.thumbnailUri.trim())
            }

            // Delete Room parent + all child records inside one atomic transaction.
            // Subquery child deletes (production_takes, environment_profiles) MUST run before production_shots.
            db.withTransaction {
                videoGenerationJobDao.deleteJobsForProject(trimmedId)
                projectSnapshotDao.deleteSnapshotsForProject(trimmedId)
                productionTakeDao.deleteTakesForProject(trimmedId)
                environmentProfileDao.deleteProfilesForProject(trimmedId)
                productionShotDao.deleteShotsForProject(trimmedId)
                finalCutReviewDao.deleteReviewsForProject(trimmedId)
                finalCutVariantDao.deleteVariantsForProject(trimmedId)
                finalCutOperationDao.deleteOperationsForProject(trimmedId)
                finalProductionReportDao.deleteReportsForProject(trimmedId)
                directorNoteDao.deleteNotesForTarget(TARGET_TYPE_PROJECT, trimmedId)

                projectDao.deleteProjectById(trimmedId)
                projectDao.deleteAutoSavedDraftById(autosaveDraftRowId(AutosaveEditorType.VIDEO_EDITOR, trimmedId))
                projectDao.deleteAutoSavedDraftById(autosaveDraftRowId(AutosaveEditorType.TIMELINE_EDITOR, trimmedId))
                projectDao.deleteAutoSavedDraftById(autosaveDraftRowId(AutosaveEditorType.TEXT_TO_VIDEO, trimmedId))
                projectDao.deleteAutoSavedDraftById(autosaveDraftRowId(AutosaveEditorType.BASIC_EDITOR, trimmedId))
                textToVideoDao.deleteProjectById(trimmedId)
                directorProjectDao.deleteDirectorProject(trimmedId)
            }

            // Delete .vcp file(s) and thumbnail via Phase 1.7 canonical path validator
            if (matchingVcps.isNotEmpty()) {
                matchingVcps.forEach { vcp ->
                    ProjectFileManager.deleteProject(appContext, vcp)
                }
            } else {
                // Ensure any orphan thumbnail or sibling file is cleaned for Room-only deletions
                ProjectFileManager.deleteProject(
                    appContext,
                    VisionCutProjectData(
                        id = trimmedId,
                        name = existingRoom?.title ?: existingTtv?.title ?: trimmedId,
                        createdTimeMs = 0L,
                        lastModifiedMs = 0L,
                        videoUri = "",
                        videoDurationMs = 0L,
                        thumbnailPath = existingRoom?.thumbnailUri.orEmpty(),
                        filePath = ""
                    )
                )
            }

            // Cancel active background generation work and remove sidecar metadata for the deleted project
            runCatching {
                com.example.engine.GenerationJobScheduler(appContext).cancelAndCleanupProjectJobs(trimmedId)
            }

            // Cancel active/enqueued background export jobs linked to the deleted project
            runCatching {
                com.example.engine.ExportMaster.getInstance(appContext).cancelJobsForProject(trimmedId)
            }

            // Clean per-project TTV cache only after verifying canonical containment inside ttv_cache
            deleteProjectTtvCacheSafely(trimmedId)

            // Shared-media safety: only remove app-private copied media if zero remaining projects reference it
            if (candidateMediaUris.isNotEmpty()) {
                val activeRemainingUris = collectAllActiveProjectMediaUris()
                MediaUriManager.deleteUnusedAppCopiedMedia(
                    context = appContext,
                    candidateUriStrings = candidateMediaUris,
                    activeReferencedUriStrings = activeRemainingUris
                )
            }

            notifyProjectsChanged()
            RepositoryResult.Success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete project '$trimmedId'", e)
            RepositoryResult.Error("Failed to delete project: ${e.message ?: "Unknown error"}", e)
        }
    }

    // --- Existing / Backward-Compatible & Per-Project Autosave API ---

    suspend fun saveProjectAutoDraft(
        title: String,
        durationSec: Float,
        clipsJson: String,
        projectId: String = DEFAULT_AUTO_DRAFT_ID
    ) = withContext(Dispatchers.IO) {
        val rawId = projectId.trim()
        val draftId = when {
            rawId.isBlank() -> DEFAULT_AUTO_DRAFT_ID
            rawId == DEFAULT_AUTO_DRAFT_ID || isScopedAutosaveRowId(rawId) -> rawId
            else -> autosaveDraftRowId(AutosaveEditorType.TIMELINE_EDITOR, rawId)
        }
        val lockKey = rawId.ifBlank { DEFAULT_AUTO_DRAFT_ID }
        projectLock(lockKey).withLock {
            db.withTransaction {
                val draft = ProjectEntity(
                    id = draftId,
                    title = title,
                    durationSeconds = durationSec,
                    lastModifiedMs = System.currentTimeMillis(),
                    isAutoSavedDraft = true,
                    clipsDataJson = clipsJson
                )
                projectDao.insertProject(draft)
            }
        }
    }

    suspend fun saveProjectAutoDraft(title: String, durationSec: Float, clipsJson: String) {
        saveProjectAutoDraft(title, durationSec, clipsJson, DEFAULT_AUTO_DRAFT_ID)
    }

    suspend fun getAutoSavedDraft(): ProjectEntity? = withContext(Dispatchers.IO) {
        projectDao.getAutoSavedDraft()
    }

    suspend fun getAllAutoSavedDrafts(): List<ProjectEntity> = withContext(Dispatchers.IO) {
        projectDao.getAllAutoSavedDrafts()
    }

    suspend fun discardAutoDraft(draftRowId: String): RepositoryResult<Unit> = withContext(Dispatchers.IO) {
        val trimmed = draftRowId.trim()
        if (trimmed.isBlank()) {
            return@withContext RepositoryResult.Error("Draft ID cannot be blank.")
        }
        try {
            projectLock(trimmed).withLock {
                db.withTransaction {
                    projectDao.deleteAutoSavedDraftById(trimmed)
                }
            }
            RepositoryResult.Success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to discard autosave draft '$trimmed'", e)
            RepositoryResult.Error("Failed to discard autosave draft: ${e.message ?: "Unknown error"}", e)
        }
    }

    // --- Video Editor Per-Project Autosave & Recovery ---

    suspend fun saveVideoEditorAutoDraft(
        state: VideoEditorAutosaveState,
        savedProjectTimestampMs: Long = 0L
    ): RepositoryResult<Unit> = withContext(Dispatchers.IO) {
        val originalId = state.projectData.id.trim()
        if (originalId.isBlank()) {
            return@withContext RepositoryResult.Error("Video project ID cannot be blank for autosave.")
        }
        try {
            projectLock(originalId).withLock {
                val now = System.currentTimeMillis()
                val payloadJson = gson.toJson(state)
                val envelope = AutosaveDraftEnvelope(
                    schemaVersion = AutosaveDraftEnvelope.CURRENT_AUTOSAVE_SCHEMA_VERSION,
                    editorType = AutosaveEditorType.VIDEO_EDITOR.name,
                    originalProjectId = originalId,
                    savedProjectTimestampMs = savedProjectTimestampMs,
                    draftUpdatedAtMs = now,
                    projectTitle = state.projectData.name.ifBlank { "Untitled Video" },
                    payloadJson = payloadJson
                )
                val durationSec = when {
                    state.projectData.projectDuration > 0f -> state.projectData.projectDuration
                    state.projectData.videoDurationMs > 0L -> state.projectData.videoDurationMs / 1000f
                    else -> 0f
                }
                val draftEntity = ProjectEntity(
                    id = autosaveDraftRowId(AutosaveEditorType.VIDEO_EDITOR, originalId),
                    title = envelope.projectTitle,
                    durationSeconds = durationSec,
                    lastModifiedMs = now,
                    thumbnailUri = state.projectData.thumbnailPath,
                    isAutoSavedDraft = true,
                    clipsDataJson = gson.toJson(envelope)
                )
                db.withTransaction {
                    projectDao.insertProject(draftEntity)
                }
            }
            RepositoryResult.Success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save Video Editor autosave draft for '$originalId'", e)
            RepositoryResult.Error("Autosave failed: ${e.message ?: "Unknown error"}", e)
        }
    }

    suspend fun getRecoverableVideoEditorDraft(
        projectId: String? = null,
        excludeProjectId: String? = null
    ): RepositoryResult<RecoverableVideoEditorDraft?> = withContext(Dispatchers.IO) {
        try {
            if (!projectId.isNullOrBlank()) {
                val trimmedId = projectId.trim()
                val rowId = autosaveDraftRowId(AutosaveEditorType.VIDEO_EDITOR, trimmedId)
                val entity = projectDao.getProjectById(rowId)?.takeIf { it.isAutoSavedDraft }
                    ?: return@withContext RepositoryResult.Success(null)
                val parsed = parseVideoEditorDraftEntity(entity)
                    ?: return@withContext RepositoryResult.Error(
                        "Autosave draft for project '$trimmedId' is corrupted and could not be restored."
                    )
                if (isSavedProjectNewerThanDraft(trimmedId, parsed.draftUpdatedAtMs)) {
                    return@withContext RepositoryResult.Success(null)
                }
                return@withContext RepositoryResult.Success(parsed)
            }

            val allDrafts = projectDao.getAllAutoSavedDrafts()
            for (entity in allDrafts) {
                if (!entity.id.startsWith(VIDEO_AUTOSAVE_PREFIX)) continue
                val parsed = parseVideoEditorDraftEntity(entity) ?: continue
                if (excludeProjectId != null && parsed.originalProjectId == excludeProjectId) continue
                if (isSavedProjectNewerThanDraft(parsed.originalProjectId, parsed.draftUpdatedAtMs)) continue
                return@withContext RepositoryResult.Success(parsed)
            }
            RepositoryResult.Success(null)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to query Video Editor recoverable drafts", e)
            RepositoryResult.Error("Failed to check autosave recovery: ${e.message ?: "Unknown error"}", e)
        }
    }

    // --- Timeline Editor Per-Project Autosave & Recovery ---

    suspend fun saveTimelineAutoDraft(
        state: TimelineEditorAutosaveState,
        savedProjectTimestampMs: Long = 0L
    ): RepositoryResult<Unit> = withContext(Dispatchers.IO) {
        val originalId = state.projectId.trim()
        if (originalId.isBlank()) {
            return@withContext RepositoryResult.Error("Timeline project ID cannot be blank for autosave.")
        }
        try {
            projectLock(originalId).withLock {
                val now = System.currentTimeMillis()
                val normalized = state.copy(
                    projectId = originalId,
                    projectTitle = state.projectTitle.ifBlank { "Untitled Timeline" }
                )
                val envelope = AutosaveDraftEnvelope(
                    schemaVersion = AutosaveDraftEnvelope.CURRENT_AUTOSAVE_SCHEMA_VERSION,
                    editorType = AutosaveEditorType.TIMELINE_EDITOR.name,
                    originalProjectId = originalId,
                    savedProjectTimestampMs = savedProjectTimestampMs,
                    draftUpdatedAtMs = now,
                    projectTitle = normalized.projectTitle,
                    payloadJson = gson.toJson(normalized)
                )
                val totalDurSec = computeTimelineDurationSec(normalized)
                val draftEntity = ProjectEntity(
                    id = autosaveDraftRowId(AutosaveEditorType.TIMELINE_EDITOR, originalId),
                    title = normalized.projectTitle,
                    durationSeconds = totalDurSec,
                    lastModifiedMs = now,
                    isAutoSavedDraft = true,
                    clipsDataJson = gson.toJson(envelope)
                )
                db.withTransaction {
                    projectDao.insertProject(draftEntity)
                }
            }
            RepositoryResult.Success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save Timeline autosave draft for '$originalId'", e)
            RepositoryResult.Error("Timeline autosave failed: ${e.message ?: "Unknown error"}", e)
        }
    }

    suspend fun saveTimelineUserProject(
        state: TimelineEditorAutosaveState
    ): RepositoryResult<ProjectEntity> = withContext(Dispatchers.IO) {
        val resolvedId = state.projectId.trim().ifBlank { "proj_${UUID.randomUUID().toString().take(12)}" }
        try {
            projectLock(resolvedId).withLock {
                val now = System.currentTimeMillis()
                val normalized = state.copy(
                    projectId = resolvedId,
                    projectTitle = state.projectTitle.ifBlank { "Untitled Timeline" }
                )
                val durationSec = computeTimelineDurationSec(normalized)
                val saved = db.withTransaction {
                    val existing = projectDao.getProjectById(resolvedId)?.takeIf { !it.isAutoSavedDraft }
                    val entity = ProjectEntity(
                        id = resolvedId,
                        title = normalized.projectTitle,
                        durationSeconds = durationSec,
                        lastModifiedMs = now,
                        thumbnailResId = existing?.thumbnailResId ?: 0,
                        thumbnailUri = existing?.thumbnailUri.orEmpty(),
                        isAutoSavedDraft = false,
                        clipsDataJson = gson.toJson(normalized)
                    )
                    projectDao.insertProject(entity)
                    projectDao.deleteAutoSavedDraftById(
                        autosaveDraftRowId(AutosaveEditorType.TIMELINE_EDITOR, resolvedId)
                    )
                    entity
                }
                RepositoryResult.Success(saved)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save Timeline project '$resolvedId'", e)
            RepositoryResult.Error("Failed to save timeline project: ${e.message ?: "Unknown error"}", e)
        }
    }

    suspend fun getTimelineProjectState(
        projectId: String?,
        excludeNewProjectId: String? = null
    ): RepositoryResult<TimelineProjectLoadResult> = withContext(Dispatchers.IO) {
        try {
            if (!projectId.isNullOrBlank()) {
                val trimmedId = projectId.trim()
                val savedEntity = projectDao.getProjectById(trimmedId)?.takeIf { !it.isAutoSavedDraft }
                    ?: return@withContext RepositoryResult.Error("Timeline project '$trimmedId' was not found.")

                val savedState = parseSavedTimelineEntity(savedEntity)
                    ?: return@withContext RepositoryResult.Error(
                        "Timeline data for \"${savedEntity.title}\" is corrupted and could not be loaded."
                    )

                val draftRowId = autosaveDraftRowId(AutosaveEditorType.TIMELINE_EDITOR, trimmedId)
                val draftEntity = projectDao.getProjectById(draftRowId)?.takeIf { it.isAutoSavedDraft }
                var recoverableDraft: RecoverableTimelineDraft? = null
                var corruptRowId: String? = null
                var corruptMsg: String? = null

                if (draftEntity != null) {
                    val parsedDraft = parseTimelineDraftEntity(draftEntity)
                    if (parsedDraft == null) {
                        corruptRowId = draftRowId
                        corruptMsg = "An autosave draft for \"${savedEntity.title}\" is corrupted. Saved version preserved."
                    } else if (parsedDraft.draftUpdatedAtMs > savedEntity.lastModifiedMs && parsedDraft.state != savedState) {
                        recoverableDraft = parsedDraft
                    }
                }

                return@withContext RepositoryResult.Success(
                    TimelineProjectLoadResult(
                        savedState = savedState,
                        savedLastModifiedMs = savedEntity.lastModifiedMs,
                        recoverableDraft = recoverableDraft,
                        corruptDraftRowId = corruptRowId,
                        corruptDraftMessage = corruptMsg
                    )
                )
            }

            // Genuinely new project: check if any interrupted timeline draft exists (never clobbering newer saved projects)
            val drafts = projectDao.getAllAutoSavedDrafts().filter { it.id.startsWith(TIMELINE_AUTOSAVE_PREFIX) }
            var foundDraft: RecoverableTimelineDraft? = null
            var corruptRowId: String? = null
            var corruptMsg: String? = null

            for (draftEntity in drafts) {
                val parsed = parseTimelineDraftEntity(draftEntity)
                if (parsed == null) {
                    if (corruptRowId == null) {
                        corruptRowId = draftEntity.id
                        corruptMsg = "Skipped a corrupted timeline recovery draft."
                    }
                    continue
                }
                if (excludeNewProjectId != null && parsed.originalProjectId == excludeNewProjectId) continue
                val savedEntity = projectDao.getProjectById(parsed.originalProjectId)?.takeIf { !it.isAutoSavedDraft }
                if (savedEntity != null && savedEntity.lastModifiedMs > parsed.draftUpdatedAtMs) {
                    continue
                }
                foundDraft = parsed
                break
            }

            RepositoryResult.Success(
                TimelineProjectLoadResult(
                    savedState = null,
                    savedLastModifiedMs = 0L,
                    recoverableDraft = foundDraft,
                    corruptDraftRowId = corruptRowId,
                    corruptDraftMessage = corruptMsg
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load timeline state for '$projectId'", e)
            RepositoryResult.Error("Failed to load timeline project: ${e.message ?: "Unknown error"}", e)
        }
    }

    // --- Basic Editor Per-Project Autosave & Recovery ---

    open suspend fun saveBasicEditorAutoDraft(
        state: BasicEditorAutosaveState,
        savedProjectTimestampMs: Long = 0L
    ): RepositoryResult<Unit> = withContext(Dispatchers.IO) {
        val originalId = state.project.id.trim()
        if (originalId.isBlank()) {
            return@withContext RepositoryResult.Error("Basic Editor project ID cannot be blank for autosave.")
        }
        try {
            projectLock(originalId).withLock {
                val now = System.currentTimeMillis()
                val safeTitle = state.project.name.trim().ifBlank { "Untitled Basic Edit" }
                val normalized = state.copy(
                    schemaVersion = BasicEditorAutosaveState.CURRENT_BASIC_SCHEMA_VERSION,
                    project = state.project.copy(
                        id = originalId,
                        name = safeTitle,
                        lastModifiedMs = now
                    )
                )
                val envelope = AutosaveDraftEnvelope(
                    schemaVersion = AutosaveDraftEnvelope.CURRENT_AUTOSAVE_SCHEMA_VERSION,
                    editorType = AutosaveEditorType.BASIC_EDITOR.name,
                    originalProjectId = originalId,
                    savedProjectTimestampMs = savedProjectTimestampMs,
                    draftUpdatedAtMs = now,
                    projectTitle = safeTitle,
                    payloadJson = gson.toJson(normalized)
                )
                val durationSec = (normalized.project.totalDurationMs.coerceAtLeast(0L)) / 1000f
                val draftEntity = ProjectEntity(
                    id = autosaveDraftRowId(AutosaveEditorType.BASIC_EDITOR, originalId),
                    title = safeTitle,
                    durationSeconds = durationSec,
                    lastModifiedMs = now,
                    isAutoSavedDraft = true,
                    clipsDataJson = gson.toJson(envelope)
                )
                db.withTransaction {
                    projectDao.insertProject(draftEntity)
                }
            }
            RepositoryResult.Success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save Basic Editor autosave draft for '$originalId'", e)
            RepositoryResult.Error("Basic Editor autosave failed: ${e.message ?: "Unknown error"}", e)
        }
    }

    open suspend fun saveBasicEditorUserProject(
        state: BasicEditorAutosaveState
    ): RepositoryResult<ProjectEntity> = withContext(Dispatchers.IO) {
        val resolvedId = state.project.id.trim()
        if (resolvedId.isBlank()) {
            return@withContext RepositoryResult.Error("Basic Editor project ID cannot be blank when saving.")
        }
        try {
            projectLock(resolvedId).withLock {
                val now = System.currentTimeMillis()
                val safeTitle = state.project.name.trim().ifBlank { "Untitled Basic Edit" }
                val normalized = state.copy(
                    schemaVersion = BasicEditorAutosaveState.CURRENT_BASIC_SCHEMA_VERSION,
                    project = state.project.copy(
                        id = resolvedId,
                        name = safeTitle,
                        lastModifiedMs = now
                    )
                )
                val durationSec = (normalized.project.totalDurationMs.coerceAtLeast(0L)) / 1000f
                val saved = db.withTransaction {
                    val existing = projectDao.getProjectById(resolvedId)?.takeIf { !it.isAutoSavedDraft }
                    val entity = ProjectEntity(
                        id = resolvedId,
                        title = safeTitle,
                        durationSeconds = durationSec,
                        lastModifiedMs = now,
                        thumbnailResId = existing?.thumbnailResId ?: 0,
                        thumbnailUri = existing?.thumbnailUri.orEmpty(),
                        isAutoSavedDraft = false,
                        clipsDataJson = gson.toJson(normalized)
                    )
                    projectDao.insertProject(entity)
                    projectDao.deleteAutoSavedDraftById(
                        autosaveDraftRowId(AutosaveEditorType.BASIC_EDITOR, resolvedId)
                    )
                    entity
                }
                notifyProjectsChanged()
                RepositoryResult.Success(saved)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save Basic Editor project '$resolvedId'", e)
            RepositoryResult.Error("Failed to save Basic Editor project: ${e.message ?: "Unknown error"}", e)
        }
    }

    suspend fun getBasicEditorProjectState(
        projectId: String?,
        excludeNewProjectId: String? = null
    ): RepositoryResult<BasicEditorProjectLoadResult> = withContext(Dispatchers.IO) {
        try {
            if (!projectId.isNullOrBlank()) {
                val trimmedId = projectId.trim()
                val savedEntity = projectDao.getProjectById(trimmedId)?.takeIf { !it.isAutoSavedDraft }
                val savedState = if (savedEntity != null) {
                    parseSavedBasicEditorEntity(savedEntity)
                        ?: return@withContext RepositoryResult.Error(
                            "Basic Editor data for \"${savedEntity.title}\" is corrupted and could not be loaded."
                        )
                } else {
                    null
                }

                val draftRowId = autosaveDraftRowId(AutosaveEditorType.BASIC_EDITOR, trimmedId)
                val draftEntity = projectDao.getProjectById(draftRowId)?.takeIf { it.isAutoSavedDraft }
                var recoverableDraft: RecoverableBasicEditorDraft? = null
                var corruptRowId: String? = null
                var corruptMsg: String? = null

                if (draftEntity != null) {
                    val parsedDraft = parseBasicEditorDraftEntity(draftEntity)
                    if (parsedDraft == null) {
                        corruptRowId = draftRowId
                        corruptMsg = if (savedEntity != null) {
                            "An autosave draft for \"${savedEntity.title}\" is corrupted. Saved version preserved."
                        } else {
                            "Autosave draft for Basic Editor project '$trimmedId' is corrupted and could not be restored."
                        }
                    } else if (savedEntity == null ||
                        (parsedDraft.draftUpdatedAtMs > savedEntity.lastModifiedMs &&
                            normalizeBasicStateForDiff(parsedDraft.state) != normalizeBasicStateForDiff(savedState))
                    ) {
                        recoverableDraft = parsedDraft
                    }
                }

                if (savedEntity == null && recoverableDraft == null && corruptRowId == null) {
                    return@withContext RepositoryResult.Error("Basic Editor project '$trimmedId' was not found.")
                }

                return@withContext RepositoryResult.Success(
                    BasicEditorProjectLoadResult(
                        savedState = savedState,
                        savedLastModifiedMs = savedEntity?.lastModifiedMs ?: 0L,
                        recoverableDraft = recoverableDraft,
                        corruptDraftRowId = corruptRowId,
                        corruptDraftMessage = corruptMsg
                    )
                )
            }

            // Genuinely new Basic Editor session: inspect autosave_basic::* drafts without touching newer saved rows
            val drafts = projectDao.getAllAutoSavedDrafts().filter { it.id.startsWith(BASIC_AUTOSAVE_PREFIX) }
            var foundDraft: RecoverableBasicEditorDraft? = null
            var corruptRowId: String? = null
            var corruptMsg: String? = null

            for (draftEntity in drafts) {
                val parsed = parseBasicEditorDraftEntity(draftEntity)
                if (parsed == null) {
                    if (corruptRowId == null) {
                        corruptRowId = draftEntity.id
                        corruptMsg = "Skipped a corrupted Basic Editor recovery draft."
                    }
                    continue
                }
                if (excludeNewProjectId != null && parsed.originalProjectId == excludeNewProjectId) continue
                val savedEntity = projectDao.getProjectById(parsed.originalProjectId)?.takeIf { !it.isAutoSavedDraft }
                if (savedEntity != null && savedEntity.lastModifiedMs >= parsed.draftUpdatedAtMs) {
                    continue
                }
                foundDraft = parsed
                break
            }

            RepositoryResult.Success(
                BasicEditorProjectLoadResult(
                    savedState = null,
                    savedLastModifiedMs = 0L,
                    recoverableDraft = foundDraft,
                    corruptDraftRowId = corruptRowId,
                    corruptDraftMessage = corruptMsg
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load Basic Editor state for '$projectId'", e)
            RepositoryResult.Error("Failed to load Basic Editor project: ${e.message ?: "Unknown error"}", e)
        }
    }

    // --- Text-to-Video Per-Project Autosave & Recovery ---

    suspend fun saveTextToVideoAutoDraft(
        project: TextToVideoProject,
        savedProjectTimestampMs: Long = 0L
    ): RepositoryResult<Unit> = withContext(Dispatchers.IO) {
        val originalId = project.id.trim()
        if (originalId.isBlank()) {
            return@withContext RepositoryResult.Error("Text-to-Video project ID cannot be blank for autosave.")
        }
        try {
            projectLock(originalId).withLock {
                val now = System.currentTimeMillis()
                val normalized = project.copy(
                    id = originalId,
                    updatedAt = maxOf(now, project.updatedAt)
                )
                val envelope = AutosaveDraftEnvelope(
                    schemaVersion = AutosaveDraftEnvelope.CURRENT_AUTOSAVE_SCHEMA_VERSION,
                    editorType = AutosaveEditorType.TEXT_TO_VIDEO.name,
                    originalProjectId = originalId,
                    savedProjectTimestampMs = savedProjectTimestampMs,
                    draftUpdatedAtMs = now,
                    projectTitle = normalized.title.ifBlank { "Untitled AI Story" },
                    payloadJson = gson.toJson(normalized)
                )
                val durSec = normalized.scenes.sumOf { it.durationSeconds.coerceAtLeast(0f).toDouble() }.toFloat()
                val draftEntity = ProjectEntity(
                    id = autosaveDraftRowId(AutosaveEditorType.TEXT_TO_VIDEO, originalId),
                    title = envelope.projectTitle,
                    durationSeconds = durSec,
                    lastModifiedMs = now,
                    isAutoSavedDraft = true,
                    clipsDataJson = gson.toJson(envelope)
                )
                db.withTransaction {
                    projectDao.insertProject(draftEntity)
                }
            }
            RepositoryResult.Success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save Text-to-Video autosave draft for '$originalId'", e)
            RepositoryResult.Error("Text-to-Video autosave failed: ${e.message ?: "Unknown error"}", e)
        }
    }

    suspend fun loadTextToVideoProjectWithRecovery(
        requestedProjectId: String?,
        excludeNewId: String? = null
    ): RepositoryResult<TtvProjectLoadWithRecoveryResult> = withContext(Dispatchers.IO) {
        try {
            if (!requestedProjectId.isNullOrBlank()) {
                val trimmedId = requestedProjectId.trim()
                val entity = textToVideoDao.getProjectById(trimmedId)
                val savedProject = if (entity != null) {
                    parseTextToVideoProjectOrNull(entity)
                        ?: return@withContext RepositoryResult.Error(
                            "Stored Text-to-Video project data for \"${entity.title}\" is corrupted."
                        )
                } else {
                    null
                }

                val draftRowId = autosaveDraftRowId(AutosaveEditorType.TEXT_TO_VIDEO, trimmedId)
                val draftEntity = projectDao.getProjectById(draftRowId)?.takeIf { it.isAutoSavedDraft }
                var recoverable: RecoverableTtvDraft? = null
                var corruptRowId: String? = null
                var corruptMsg: String? = null

                if (draftEntity != null) {
                    val parsedDraft = parseTtvDraftEntity(draftEntity)
                    if (parsedDraft == null) {
                        corruptRowId = draftRowId
                        corruptMsg = if (savedProject != null) {
                            "Autosave draft for \"${savedProject.title}\" is corrupted. Saved project preserved."
                        } else {
                            "Autosave draft for project '$trimmedId' is corrupted and could not be restored."
                        }
                    } else if (entity == null || (parsedDraft.draftUpdatedAtMs > entity.lastModifiedMs && parsedDraft.project != savedProject)) {
                        recoverable = parsedDraft
                    }
                }

                return@withContext RepositoryResult.Success(
                    TtvProjectLoadWithRecoveryResult(
                        savedProject = savedProject,
                        recoverableDraft = recoverable,
                        corruptDraftRowId = corruptRowId,
                        corruptDraftMessage = corruptMsg
                    )
                )
            }

            // New TTV session: inspect TTV autosave drafts + incomplete saved TTV sessions (excluding COMPLETED/READY_FOR_EXPORT)
            val candidates = mutableListOf<RecoverableTtvDraft>()
            var corruptRowId: String? = null
            var corruptMsg: String? = null

            val drafts = projectDao.getAllAutoSavedDrafts().filter { it.id.startsWith(TTV_AUTOSAVE_PREFIX) }
            for (draftEntity in drafts) {
                val parsed = parseTtvDraftEntity(draftEntity)
                if (parsed == null) {
                    if (corruptRowId == null) {
                        corruptRowId = draftEntity.id
                        corruptMsg = "Skipped a corrupted Text-to-Video autosave draft."
                    }
                    continue
                }
                if (excludeNewId != null && parsed.originalProjectId == excludeNewId) continue
                val savedEntity = textToVideoDao.getProjectById(parsed.originalProjectId)
                if (savedEntity != null && savedEntity.lastModifiedMs > parsed.draftUpdatedAtMs) {
                    continue
                }
                candidates.add(parsed)
            }

            val ttvEntities = textToVideoDao.getAllProjectsOnce()
            for (entity in ttvEntities) {
                if (excludeNewId != null && entity.id == excludeNewId) continue
                val parsed = parseTextToVideoProjectOrNull(entity) ?: continue
                val isIncomplete = parsed.status != TtvProjectStatus.COMPLETED &&
                    parsed.status != TtvProjectStatus.READY_FOR_EXPORT
                if (isIncomplete && parsed.scenes.isNotEmpty()) {
                    candidates.add(
                        RecoverableTtvDraft(
                            draftRowId = null,
                            originalProjectId = parsed.id,
                            draftUpdatedAtMs = entity.lastModifiedMs,
                            savedProjectTimestampMs = entity.lastModifiedMs,
                            project = parsed,
                            isFromAutosaveDraftRow = false
                        )
                    )
                }
            }

            val best = candidates.maxByOrNull { it.draftUpdatedAtMs }
            RepositoryResult.Success(
                TtvProjectLoadWithRecoveryResult(
                    savedProject = null,
                    recoverableDraft = best,
                    corruptDraftRowId = corruptRowId,
                    corruptDraftMessage = corruptMsg
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed checking TTV recovery", e)
            RepositoryResult.Error("Failed to load Text-to-Video project: ${e.message ?: "Unknown error"}", e)
        }
    }

    suspend fun saveUserProject(id: String, title: String, durationSec: Float, clipsJson: String) =
        withContext(Dispatchers.IO) {
            val resolvedId = id.ifBlank { "proj_${UUID.randomUUID().toString().take(12)}" }
            projectLock(resolvedId).withLock {
                db.withTransaction {
                    val existing = projectDao.getProjectById(resolvedId)
                    val project = ProjectEntity(
                        id = resolvedId,
                        title = title,
                        durationSeconds = durationSec,
                        lastModifiedMs = System.currentTimeMillis(),
                        thumbnailResId = existing?.thumbnailResId ?: 0,
                        thumbnailUri = existing?.thumbnailUri.orEmpty(),
                        isAutoSavedDraft = false,
                        clipsDataJson = clipsJson
                    )
                    projectDao.insertProject(project)
                }
            }
        }

    suspend fun recordExport(record: ExportRecord) = withContext(Dispatchers.IO) {
        val entity = ExportHistoryEntity(
            id = record.id,
            timestampMs = record.timestampMs,
            title = record.title,
            platformId = record.platform.id,
            resolution = record.resolution,
            framerate = record.framerate,
            durationSeconds = record.durationSeconds,
            fileSizeMb = record.fileSizeMb,
            fileUri = record.fileUri
        )
        exportHistoryDao.insertExportRecord(entity)
    }

    suspend fun importMediaItem(
        name: String,
        uri: String,
        type: String,
        durationMs: Long,
        sizeBytes: Long
    ) = withContext(Dispatchers.IO) {
        val item = MediaItemEntity(
            id = "media_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
            name = name,
            uri = uri,
            mediaType = type,
            durationMs = durationMs,
            sizeBytes = sizeBytes
        )
        mediaDao.insertMediaItem(item)
    }

    // --- Internal Merging & Safety Helpers ---

    private fun mergeProjectSources(
        vcpProjects: List<VisionCutProjectData>,
        roomProjects: List<ProjectEntity>,
        ttvEntities: List<TextToVideoProjectEntity>,
        includeAutoSavedDrafts: Boolean
    ): List<UnifiedProjectRecord> {
        val vcpById = vcpProjects.associateBy { it.id }
        val roomById = roomProjects.associateBy { it.id }
        val ttvById = ttvEntities.associateBy { it.id }

        val allIds = LinkedHashSet<String>().apply {
            addAll(vcpById.keys)
            addAll(ttvById.keys)
            addAll(roomById.keys)
        }

        val records = mutableListOf<UnifiedProjectRecord>()
        for (id in allIds) {
            if (id.isBlank()) continue
            val record = mergeSingleProject(
                id = id,
                vcp = vcpById[id],
                room = roomById[id],
                ttv = ttvById[id]
            )
            if (!includeAutoSavedDrafts && record.isAutoSavedDraft) continue
            records.add(record)
        }
        return records.sortedByDescending { it.lastModifiedMs }
    }

    private fun mergeSingleProject(
        id: String,
        vcp: VisionCutProjectData?,
        room: ProjectEntity?,
        ttv: TextToVideoProjectEntity?
    ): UnifiedProjectRecord {
        val sources = LinkedHashSet<ProjectSourceType>().apply {
            if (vcp != null) add(ProjectSourceType.VCP_FILE)
            if (room != null) add(ProjectSourceType.ROOM_PROJECT)
            if (ttv != null) add(ProjectSourceType.TEXT_TO_VIDEO)
        }

        val primarySource = when {
            vcp != null -> ProjectSourceType.VCP_FILE
            ttv != null -> ProjectSourceType.TEXT_TO_VIDEO
            else -> ProjectSourceType.ROOM_PROJECT
        }

        val parsedTtv = ttv?.let { parseTextToVideoProjectOrNull(it) }
        val ttvDurationMs = parsedTtv?.scenes
            ?.sumOf { (it.durationSeconds.coerceAtLeast(0f) * 1000f).toDouble() }
            ?.toLong() ?: 0L
        val ttvVideoUri = parsedTtv?.scenes
            ?.firstOrNull { it.generatedMediaUri.isNotBlank() }
            ?.generatedMediaUri
            .orEmpty()

        // Prefer the title from whichever source was modified most recently
        val candidateTitles = listOfNotNull(
            vcp?.let { it.lastModifiedMs to it.name },
            ttv?.let { it.lastModifiedMs to it.title },
            room?.let { it.lastModifiedMs to it.title }
        ).filter { it.second.isNotBlank() }
        val resolvedTitle = candidateTitles
            .maxByOrNull { it.first }
            ?.second
            ?: "Untitled Project"

        val lastModifiedMs = listOfNotNull(
            vcp?.lastModifiedMs,
            ttv?.lastModifiedMs,
            room?.lastModifiedMs
        ).maxOrNull() ?: 0L

        val durationMs = when {
            vcp != null && vcp.videoDurationMs > 0L -> vcp.videoDurationMs
            vcp != null && vcp.projectDuration > 0f -> (vcp.projectDuration * 1000f).toLong()
            ttvDurationMs > 0L -> ttvDurationMs
            room != null && room.durationSeconds > 0f -> (room.durationSeconds * 1000f).toLong()
            else -> 0L
        }

        val thumbnailPath = vcp?.thumbnailPath?.ifBlank { null }
            ?: room?.thumbnailUri?.ifBlank { null }
            ?: ttvVideoUri

        val videoUri = vcp?.videoUri?.ifBlank { null }
            ?: ttvVideoUri

        val isAutoDraft = room?.isAutoSavedDraft == true && vcp == null && ttv == null

        return UnifiedProjectRecord(
            id = id,
            title = resolvedTitle,
            primarySource = primarySource,
            sources = sources,
            lastModifiedMs = lastModifiedMs,
            durationMs = durationMs,
            thumbnailPath = thumbnailPath,
            videoUri = videoUri,
            filePath = vcp?.filePath.orEmpty(),
            sceneCount = parsedTtv?.scenes?.size ?: ttv?.sceneCount ?: 0,
            isAutoSavedDraft = isAutoDraft,
            vcpProject = vcp,
            roomProject = room,
            textToVideoEntity = ttv
        )
    }

    private fun parseTextToVideoProjectOrNull(entity: TextToVideoProjectEntity): TextToVideoProject? {
        if (entity.projectJson.isBlank()) return null
        return try {
            gson.fromJson(entity.projectJson, TextToVideoProject::class.java)
        } catch (e: Exception) {
            Log.w(TAG, "Skipping corrupt projectJson for TTV project '${entity.id}': ${e.message}")
            null
        }
    }

    private fun collectTtvEntityMediaUris(entity: TextToVideoProjectEntity): Set<String> {
        val uris = mutableSetOf<String>()
        val parsed = parseTextToVideoProjectOrNull(entity) ?: return uris
        parsed.scenes.forEach { scene ->
            if (scene.generatedMediaUri.isNotBlank()) uris.add(scene.generatedMediaUri.trim())
            if (scene.generatedVoiceUri.isNotBlank()) uris.add(scene.generatedVoiceUri.trim())
            if (scene.previousMediaUri.isNotBlank()) uris.add(scene.previousMediaUri.trim())
        }
        parsed.characters.forEach { character ->
            if (character.referenceImageUri.isNotBlank()) uris.add(character.referenceImageUri.trim())
            character.referenceAssets.forEach { assetUri ->
                if (assetUri.isNotBlank()) uris.add(assetUri.trim())
            }
        }
        return uris
    }

    private suspend fun collectAllActiveProjectMediaUris(): Set<String> {
        val activeUris = mutableSetOf<String>()
        ProjectFileManager.listSavedProjects(appContext).forEach { vcp ->
            activeUris.addAll(ProjectFileManager.collectReferencedMediaUris(vcp))
        }
        textToVideoDao.getAllProjects().first().forEach { ttv ->
            activeUris.addAll(collectTtvEntityMediaUris(ttv))
        }
        projectDao.getAllProjects().first().forEach { room ->
            if (room.thumbnailUri.isNotBlank()) activeUris.add(room.thumbnailUri.trim())
            if (room.clipsDataJson.isNotBlank()) {
                FILE_URI_REGEX.findAll(room.clipsDataJson).forEach { match ->
                    activeUris.add(match.value)
                }
            }
        }
        return activeUris
    }

    private fun deleteProjectTtvCacheSafely(projectId: String) {
        if (projectId.isBlank() || projectId.contains("/") || projectId.contains("\\") || projectId.contains("..")) {
            Log.w(TAG, "Skipped TTV cache deletion for unsafe project id: $projectId")
            return
        }
        val ttvBaseDir = File(appContext.filesDir, "ttv_cache")
        val targetDir = File(ttvBaseDir, projectId)
        val isContained = try {
            val baseCanonical = ttvBaseDir.canonicalPath
            val targetCanonical = targetDir.canonicalPath
            targetCanonical.startsWith("$baseCanonical${File.separator}")
        } catch (_: Exception) {
            false
        }
        if (isContained && targetDir.exists()) {
            TextToVideoAssetCache(appContext).deleteProjectCache(projectId)
        }
    }

    private suspend fun isSavedProjectNewerThanDraft(originalProjectId: String, draftUpdatedAtMs: Long): Boolean {
        val savedRoom = projectDao.getProjectById(originalProjectId)?.takeIf { !it.isAutoSavedDraft }
        val savedVcp = ProjectFileManager.findProjectFilesById(appContext, originalProjectId)
            .mapNotNull { ProjectFileManager.loadProjectFromFile(it) }
            .maxByOrNull { it.lastModifiedMs }
        val latestSavedMs = maxOf(savedRoom?.lastModifiedMs ?: 0L, savedVcp?.lastModifiedMs ?: 0L)
        return latestSavedMs > draftUpdatedAtMs
    }

    private fun parseDraftEnvelope(
        entity: ProjectEntity,
        expectedEditorType: AutosaveEditorType
    ): AutosaveDraftEnvelope? {
        if (entity.clipsDataJson.isBlank()) return null
        return try {
            val root = JsonParser.parseString(entity.clipsDataJson)
            if (!root.isJsonObject) return null
            val obj = root.asJsonObject
            if (!obj.has("editorType") || !obj.has("originalProjectId") || !obj.has("payloadJson")) {
                return null
            }
            val envelope = gson.fromJson(obj, AutosaveDraftEnvelope::class.java) ?: return null
            if (envelope.editorType != expectedEditorType.name) return null
            if (envelope.originalProjectId.isBlank() || envelope.payloadJson.isBlank()) return null
            envelope
        } catch (e: Exception) {
            Log.w(TAG, "Corrupted autosave envelope in '${entity.id}': ${e.message}")
            null
        }
    }

    private fun parseVideoEditorDraftEntity(entity: ProjectEntity): RecoverableVideoEditorDraft? {
        val envelope = parseDraftEnvelope(entity, AutosaveEditorType.VIDEO_EDITOR) ?: return null
        return try {
            val root = JsonParser.parseString(envelope.payloadJson)
            if (!root.isJsonObject) return null
            val obj = root.asJsonObject
            val projectJsonEl = obj.get("projectData") ?: return null
            if (!projectJsonEl.isJsonObject) return null
            when (val validated = ProjectFileManager.parseAndValidateVcpJson(projectJsonEl.toString())) {
                is VcpLoadResult.Error -> {
                    Log.w(TAG, "Rejected corrupt Video Editor draft '${entity.id}': ${validated.message}")
                    null
                }
                is VcpLoadResult.Success -> {
                    val state = gson.fromJson(obj, VideoEditorAutosaveState::class.java) ?: return null
                    val safeState = state.copy(projectData = validated.project)
                    RecoverableVideoEditorDraft(
                        draftRowId = entity.id,
                        originalProjectId = validated.project.id.ifBlank { envelope.originalProjectId },
                        draftUpdatedAtMs = envelope.draftUpdatedAtMs.takeIf { it > 0L } ?: entity.lastModifiedMs,
                        savedProjectTimestampMs = envelope.savedProjectTimestampMs,
                        state = safeState
                    )
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed parsing Video Editor draft '${entity.id}': ${e.message}")
            null
        }
    }

    private fun parseTimelineDraftEntity(entity: ProjectEntity): RecoverableTimelineDraft? {
        val envelope = parseDraftEnvelope(entity, AutosaveEditorType.TIMELINE_EDITOR) ?: return null
        return try {
            val root = JsonParser.parseString(envelope.payloadJson)
            if (!root.isJsonObject) return null
            val obj = root.asJsonObject
            if (!obj.has("projectId") || !obj.has("videoClips")) return null
            val parsed = gson.fromJson(obj, TimelineEditorAutosaveState::class.java) ?: return null
            val normalized = sanitizeTimelineState(parsed, envelope.originalProjectId, entity.title)
            RecoverableTimelineDraft(
                draftRowId = entity.id,
                originalProjectId = normalized.projectId,
                draftUpdatedAtMs = envelope.draftUpdatedAtMs.takeIf { it > 0L } ?: entity.lastModifiedMs,
                savedProjectTimestampMs = envelope.savedProjectTimestampMs,
                state = normalized
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed parsing Timeline draft '${entity.id}': ${e.message}")
            null
        }
    }

    private fun parseSavedTimelineEntity(entity: ProjectEntity): TimelineEditorAutosaveState? {
        val raw = entity.clipsDataJson.trim()
        if (raw.isBlank()) {
            return TimelineEditorAutosaveState(
                projectId = entity.id,
                projectTitle = entity.title.ifBlank { "Untitled Project" },
                totalDurationSec = entity.durationSeconds.takeIf { it > 0f } ?: 60f
            )
        }
        return try {
            val root = JsonParser.parseString(raw)
            when {
                root.isJsonObject -> {
                    val obj = root.asJsonObject
                    if (!obj.has("videoClips") && !obj.has("projectId")) {
                        return null
                    }
                    val parsed = gson.fromJson(obj, TimelineEditorAutosaveState::class.java) ?: return null
                    sanitizeTimelineState(parsed, entity.id, entity.title)
                }
                root.isJsonArray -> {
                    val listType = object : TypeToken<List<SerializableTimelineClip>>() {}.type
                    val clips: List<SerializableTimelineClip> = gson.fromJson(root, listType) ?: emptyList()
                    TimelineEditorAutosaveState(
                        projectId = entity.id,
                        projectTitle = entity.title.ifBlank { "Untitled Project" },
                        totalDurationSec = entity.durationSeconds.takeIf { it > 0f } ?: 60f,
                        videoClips = clips.filter { it.typeName.isBlank() || it.typeName == "VIDEO" },
                        audioClips = clips.filter { it.typeName == "AUDIO" },
                        textClips = clips.filter { it.typeName == "TEXT" },
                        effectClips = clips.filter { it.typeName == "EFFECT" },
                        stickerClips = clips.filter { it.typeName == "STICKER" }
                    )
                }
                else -> null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed parsing saved timeline '${entity.id}': ${e.message}")
            null
        }
    }

    private fun parseTtvDraftEntity(entity: ProjectEntity): RecoverableTtvDraft? {
        val envelope = parseDraftEnvelope(entity, AutosaveEditorType.TEXT_TO_VIDEO) ?: return null
        return try {
            val parsed = gson.fromJson(envelope.payloadJson, TextToVideoProject::class.java) ?: return null
            if (parsed.id.isBlank()) return null
            val hasMeaningfulContent = parsed.rawPrompt.isNotBlank() ||
                parsed.title.isNotBlank() ||
                parsed.scenes.isNotEmpty()
            if (!hasMeaningfulContent) return null
            RecoverableTtvDraft(
                draftRowId = entity.id,
                originalProjectId = parsed.id,
                draftUpdatedAtMs = envelope.draftUpdatedAtMs.takeIf { it > 0L } ?: entity.lastModifiedMs,
                savedProjectTimestampMs = envelope.savedProjectTimestampMs,
                project = parsed,
                isFromAutosaveDraftRow = true
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed parsing TTV autosave draft '${entity.id}': ${e.message}")
            null
        }
    }

    @Suppress("UNNECESSARY_ELVIS", "USELESS_ELVIS")
    private fun sanitizeTimelineState(
        raw: TimelineEditorAutosaveState,
        fallbackId: String,
        fallbackTitle: String
    ): TimelineEditorAutosaveState {
        return raw.copy(
            projectId = (raw.projectId ?: fallbackId).ifBlank { fallbackId },
            projectTitle = (raw.projectTitle ?: fallbackTitle).ifBlank { fallbackTitle.ifBlank { "Untitled Project" } },
            activeAspectRatio = (raw.activeAspectRatio ?: "16:9").ifBlank { "16:9" },
            trackOrder = (raw.trackOrder ?: TimelineEditorAutosaveState.DEFAULT_TRACK_ORDER)
                .filterNotNull()
                .ifEmpty { TimelineEditorAutosaveState.DEFAULT_TRACK_ORDER },
            videoClips = (raw.videoClips ?: emptyList()).filterNotNull(),
            audioClips = (raw.audioClips ?: emptyList()).filterNotNull(),
            textClips = (raw.textClips ?: emptyList()).filterNotNull(),
            effectClips = (raw.effectClips ?: emptyList()).filterNotNull(),
            stickerClips = (raw.stickerClips ?: emptyList()).filterNotNull()
        )
    }

    private fun computeTimelineDurationSec(state: TimelineEditorAutosaveState): Float {
        val allClips = state.videoClips + state.audioClips + state.textClips + state.effectClips + state.stickerClips
        return allClips.maxOfOrNull { (it.startOffsetSeconds + it.durationSeconds).coerceAtLeast(0f) } ?: 0f
    }

    private fun parseBasicEditorDraftEntity(entity: ProjectEntity): RecoverableBasicEditorDraft? {
        val envelope = parseDraftEnvelope(entity, AutosaveEditorType.BASIC_EDITOR) ?: return null
        return try {
            val root = JsonParser.parseString(envelope.payloadJson)
            if (!root.isJsonObject) return null
            val obj = root.asJsonObject
            val projectEl = obj.get("project") ?: return null
            if (!projectEl.isJsonObject) return null
            val projectObj = projectEl.asJsonObject
            if (!projectObj.has("id") || !projectObj.has("videoClips") || !projectObj.get("videoClips").isJsonArray) {
                return null
            }
            val parsed = gson.fromJson(obj, BasicEditorAutosaveState::class.java) ?: return null
            val sanitized = sanitizeBasicEditorState(parsed, envelope.originalProjectId, entity.title) ?: return null
            RecoverableBasicEditorDraft(
                draftRowId = entity.id,
                originalProjectId = sanitized.project.id,
                draftUpdatedAtMs = envelope.draftUpdatedAtMs.takeIf { it > 0L } ?: entity.lastModifiedMs,
                savedProjectTimestampMs = envelope.savedProjectTimestampMs,
                state = sanitized
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed parsing Basic Editor draft '${entity.id}': ${e.message}")
            null
        }
    }

    private fun parseSavedBasicEditorEntity(entity: ProjectEntity): BasicEditorAutosaveState? {
        val raw = entity.clipsDataJson.trim()
        if (raw.isBlank()) return null
        return try {
            val root = JsonParser.parseString(raw)
            if (!root.isJsonObject) return null
            val obj = root.asJsonObject
            val parsed = when {
                obj.has("project") && obj.get("project").isJsonObject -> {
                    val projObj = obj.getAsJsonObject("project")
                    if (!projObj.has("videoClips") || !projObj.get("videoClips").isJsonArray) return null
                    gson.fromJson(obj, BasicEditorAutosaveState::class.java)
                }
                obj.has("videoClips") && obj.get("videoClips").isJsonArray -> {
                    val directProject = gson.fromJson(obj, BasicTimelineProject::class.java) ?: return null
                    BasicEditorAutosaveState(project = directProject)
                }
                else -> return null
            } ?: return null
            sanitizeBasicEditorState(parsed, entity.id, entity.title)
        } catch (e: Exception) {
            Log.w(TAG, "Failed parsing saved Basic Editor project '${entity.id}': ${e.message}")
            null
        }
    }

    @Suppress("UNNECESSARY_ELVIS", "USELESS_ELVIS")
    private fun sanitizeBasicEditorState(
        raw: BasicEditorAutosaveState,
        fallbackId: String,
        fallbackTitle: String
    ): BasicEditorAutosaveState? {
        val rawProj = raw.project ?: return null
        val resolvedId = (rawProj.id ?: fallbackId).trim().ifBlank { fallbackId.trim() }
        if (resolvedId.isBlank()) return null
        val resolvedTitle = (rawProj.name ?: fallbackTitle).trim().ifBlank {
            fallbackTitle.trim().ifBlank { "Untitled Basic Edit" }
        }
        val safeClips = (rawProj.videoClips ?: emptyList()).filterNotNull()
        val safeAudio = (rawProj.audioClips ?: emptyList()).filterNotNull()
        val safeTexts = (rawProj.textLayers ?: emptyList()).filterNotNull()
        val safeStickers = (rawProj.stickerLayers ?: emptyList()).filterNotNull()
        val safeProject = rawProj.copy(
            id = resolvedId,
            name = resolvedTitle,
            videoClips = safeClips,
            audioClips = safeAudio,
            textLayers = safeTexts,
            stickerLayers = safeStickers
        )
        val safeSelectedClipId = raw.selectedClipId?.takeIf { id -> safeClips.any { it.id == id } }
            ?: safeClips.firstOrNull()?.id
        val safeZoom = if (raw.timelineZoom.isFinite()) raw.timelineZoom.coerceIn(0.5f, 2.5f) else 1.0f
        return raw.copy(
            schemaVersion = raw.schemaVersion.takeIf { it > 0 } ?: BasicEditorAutosaveState.CURRENT_BASIC_SCHEMA_VERSION,
            project = safeProject,
            selectedClipId = safeSelectedClipId,
            selectedTextId = raw.selectedTextId?.takeIf { id -> safeTexts.any { it.id == id } },
            selectedStickerId = raw.selectedStickerId?.takeIf { id -> safeStickers.any { it.id == id } },
            timelineZoom = safeZoom
        )
    }

    private fun normalizeBasicStateForDiff(state: BasicEditorAutosaveState?): BasicEditorAutosaveState? {
        if (state == null) return null
        return state.copy(
            project = state.project.copy(
                currentPlayheadMs = 0L,
                lastModifiedMs = 0L
            )
        )
    }

    companion object {
        private const val TAG = "VisionCutRepository"
        private const val DEFAULT_AUTO_DRAFT_ID = "draft_autosave"
        const val VIDEO_AUTOSAVE_PREFIX = "autosave_video::"
        const val TIMELINE_AUTOSAVE_PREFIX = "autosave_timeline::"
        const val TTV_AUTOSAVE_PREFIX = "autosave_ttv::"
        const val BASIC_AUTOSAVE_PREFIX = "autosave_basic::"
        private const val TARGET_TYPE_PROJECT = "PROJECT"
        private val FILE_URI_REGEX = Regex("file://[^\"\\\\\\s,}]+")
        private val projectMutexes = ConcurrentHashMap<String, Mutex>()

        fun projectLock(projectId: String): Mutex {
            val key = projectId.trim().ifBlank { DEFAULT_AUTO_DRAFT_ID }
            return projectMutexes.computeIfAbsent(key) { Mutex() }
        }

        fun autosaveDraftRowId(editorType: AutosaveEditorType, originalProjectId: String): String {
            val prefix = when (editorType) {
                AutosaveEditorType.VIDEO_EDITOR -> VIDEO_AUTOSAVE_PREFIX
                AutosaveEditorType.TIMELINE_EDITOR -> TIMELINE_AUTOSAVE_PREFIX
                AutosaveEditorType.TEXT_TO_VIDEO -> TTV_AUTOSAVE_PREFIX
                AutosaveEditorType.BASIC_EDITOR -> BASIC_AUTOSAVE_PREFIX
            }
            return "$prefix${originalProjectId.trim()}"
        }

        fun isScopedAutosaveRowId(rowId: String): Boolean {
            return rowId.startsWith(VIDEO_AUTOSAVE_PREFIX) ||
                rowId.startsWith(TIMELINE_AUTOSAVE_PREFIX) ||
                rowId.startsWith(TTV_AUTOSAVE_PREFIX) ||
                rowId.startsWith(BASIC_AUTOSAVE_PREFIX)
        }

        fun isBasicEditorRoomProject(entity: ProjectEntity?): Boolean {
            val raw = entity?.clipsDataJson?.trim().orEmpty()
            if (raw.isBlank() || !raw.startsWith("{")) return false
            return try {
                val obj = JsonParser.parseString(raw).asJsonObject
                obj.has("project") && obj.get("project").isJsonObject &&
                    obj.getAsJsonObject("project").has("videoClips")
            } catch (_: Exception) {
                false
            }
        }
    }
}
