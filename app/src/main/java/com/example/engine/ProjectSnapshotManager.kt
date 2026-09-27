package com.example.engine

import android.content.Context
import com.example.domain.db.AppDatabase
import com.example.domain.db.ProjectSnapshotEntity
import com.example.domain.model.ProjectSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * ProjectSnapshotManager:
 * Creates automatic checkpoints before destructive / major AI transformations:
 * - AI rewrite
 * - Scene regeneration
 * - Timeline generation
 * - Bulk changes
 * Allows non-destructive restoration, renaming, and management.
 */
class ProjectSnapshotManager(private val context: Context) {

    private val db = AppDatabase.getDatabase(context)

    fun getSnapshotsForProject(projectId: String): Flow<List<ProjectSnapshot>> {
        return db.projectSnapshotDao().getSnapshotsForProject(projectId).map { entities ->
            entities.map { entity ->
                ProjectSnapshot(
                    id = entity.id,
                    projectId = entity.projectId,
                    title = entity.title,
                    description = entity.description,
                    timestamp = entity.timestampMs,
                    sceneCount = entity.sceneCount,
                    stateJson = entity.stateJson
                )
            }
        }
    }

    suspend fun saveSnapshot(
        projectId: String,
        title: String,
        description: String,
        sceneCount: Int,
        stateJson: String
    ): ProjectSnapshot {
        val snapshot = ProjectSnapshot(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            title = title,
            description = description,
            timestamp = System.currentTimeMillis(),
            sceneCount = sceneCount,
            stateJson = stateJson
        )

        db.projectSnapshotDao().insertSnapshot(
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

        return snapshot
    }

    suspend fun deleteSnapshot(snapshotId: String) {
        db.projectSnapshotDao().deleteSnapshotById(snapshotId)
    }

    suspend fun renameSnapshot(snapshotId: String, newTitle: String) {
        db.projectSnapshotDao().renameSnapshot(snapshotId, newTitle)
    }
}
