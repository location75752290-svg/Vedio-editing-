package com.example.domain.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Non-destructive Room schema migrations targeting [AppDatabase] version 6.
 *
 * Historical schema JSONs for v1–v5 are not present in this repository, so every migration
 * delegates to [ensureV6Schema], which:
 * 1. Creates any missing v6 tables with exact `CREATE TABLE IF NOT EXISTS` DDL from `6.json`.
 * 2. Adds any missing columns to pre-existing tables via `PRAGMA table_info` + `ALTER TABLE`,
 *    preserving all existing user project rows without ever dropping or truncating data.
 */
object DatabaseMigrations {

    private data class ColumnSpec(
        val name: String,
        val sqlType: String,
        val notNull: Boolean,
        val defaultSql: String
    )

    private data class TableSpec(
        val name: String,
        val createSql: String,
        val columns: List<ColumnSpec>
    )

    private val V6_TABLES: List<TableSpec> = listOf(
        TableSpec(
            name = "projects",
            createSql = "CREATE TABLE IF NOT EXISTS `projects` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `durationSeconds` REAL NOT NULL, `lastModifiedMs` INTEGER NOT NULL, `thumbnailResId` INTEGER NOT NULL, `thumbnailUri` TEXT NOT NULL, `isAutoSavedDraft` INTEGER NOT NULL, `clipsDataJson` TEXT NOT NULL, PRIMARY KEY(`id`))",
            columns = listOf(
                ColumnSpec("id", "TEXT", true, "''"),
                ColumnSpec("title", "TEXT", true, "''"),
                ColumnSpec("durationSeconds", "REAL", true, "0.0"),
                ColumnSpec("lastModifiedMs", "INTEGER", true, "0"),
                ColumnSpec("thumbnailResId", "INTEGER", true, "0"),
                ColumnSpec("thumbnailUri", "TEXT", true, "''"),
                ColumnSpec("isAutoSavedDraft", "INTEGER", true, "0"),
                ColumnSpec("clipsDataJson", "TEXT", true, "''")
            )
        ),
        TableSpec(
            name = "export_history",
            createSql = "CREATE TABLE IF NOT EXISTS `export_history` (`id` TEXT NOT NULL, `timestampMs` INTEGER NOT NULL, `title` TEXT NOT NULL, `platformId` TEXT NOT NULL, `resolution` TEXT NOT NULL, `framerate` TEXT NOT NULL, `durationSeconds` REAL NOT NULL, `fileSizeMb` REAL NOT NULL, `fileUri` TEXT NOT NULL, PRIMARY KEY(`id`))",
            columns = listOf(
                ColumnSpec("id", "TEXT", true, "''"),
                ColumnSpec("timestampMs", "INTEGER", true, "0"),
                ColumnSpec("title", "TEXT", true, "''"),
                ColumnSpec("platformId", "TEXT", true, "''"),
                ColumnSpec("resolution", "TEXT", true, "''"),
                ColumnSpec("framerate", "TEXT", true, "''"),
                ColumnSpec("durationSeconds", "REAL", true, "0.0"),
                ColumnSpec("fileSizeMb", "REAL", true, "0.0"),
                ColumnSpec("fileUri", "TEXT", true, "''")
            )
        ),
        TableSpec(
            name = "media_items",
            createSql = "CREATE TABLE IF NOT EXISTS `media_items` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `uri` TEXT NOT NULL, `mediaType` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, `sizeBytes` INTEGER NOT NULL, `addedAtMs` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            columns = listOf(
                ColumnSpec("id", "TEXT", true, "''"),
                ColumnSpec("name", "TEXT", true, "''"),
                ColumnSpec("uri", "TEXT", true, "''"),
                ColumnSpec("mediaType", "TEXT", true, "''"),
                ColumnSpec("durationMs", "INTEGER", true, "0"),
                ColumnSpec("sizeBytes", "INTEGER", true, "0"),
                ColumnSpec("addedAtMs", "INTEGER", true, "0")
            )
        ),
        TableSpec(
            name = "text_to_video_projects",
            createSql = "CREATE TABLE IF NOT EXISTS `text_to_video_projects` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `rawPrompt` TEXT NOT NULL, `categoryName` TEXT NOT NULL, `visualStyleName` TEXT NOT NULL, `aspectRatioName` TEXT NOT NULL, `statusName` TEXT NOT NULL, `sceneCount` INTEGER NOT NULL, `projectJson` TEXT NOT NULL, `lastModifiedMs` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            columns = listOf(
                ColumnSpec("id", "TEXT", true, "''"),
                ColumnSpec("title", "TEXT", true, "''"),
                ColumnSpec("rawPrompt", "TEXT", true, "''"),
                ColumnSpec("categoryName", "TEXT", true, "''"),
                ColumnSpec("visualStyleName", "TEXT", true, "''"),
                ColumnSpec("aspectRatioName", "TEXT", true, "''"),
                ColumnSpec("statusName", "TEXT", true, "''"),
                ColumnSpec("sceneCount", "INTEGER", true, "0"),
                ColumnSpec("projectJson", "TEXT", true, "''"),
                ColumnSpec("lastModifiedMs", "INTEGER", true, "0")
            )
        ),
        TableSpec(
            name = "video_generation_jobs",
            createSql = "CREATE TABLE IF NOT EXISTS `video_generation_jobs` (`jobId` TEXT NOT NULL, `provider` TEXT NOT NULL, `sceneId` TEXT NOT NULL, `projectId` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `submittedAt` INTEGER NOT NULL, `status` TEXT NOT NULL, `progress` REAL NOT NULL, `remoteResultUrl` TEXT, `localAssetPath` TEXT, `errorCode` TEXT, `errorMessage` TEXT, `retryCount` INTEGER NOT NULL, PRIMARY KEY(`jobId`))",
            columns = listOf(
                ColumnSpec("jobId", "TEXT", true, "''"),
                ColumnSpec("provider", "TEXT", true, "''"),
                ColumnSpec("sceneId", "TEXT", true, "''"),
                ColumnSpec("projectId", "TEXT", true, "''"),
                ColumnSpec("sessionId", "TEXT", true, "''"),
                ColumnSpec("submittedAt", "INTEGER", true, "0"),
                ColumnSpec("status", "TEXT", true, "''"),
                ColumnSpec("progress", "REAL", true, "0.0"),
                ColumnSpec("remoteResultUrl", "TEXT", false, "NULL"),
                ColumnSpec("localAssetPath", "TEXT", false, "NULL"),
                ColumnSpec("errorCode", "TEXT", false, "NULL"),
                ColumnSpec("errorMessage", "TEXT", false, "NULL"),
                ColumnSpec("retryCount", "INTEGER", true, "0")
            )
        ),
        TableSpec(
            name = "project_snapshots",
            createSql = "CREATE TABLE IF NOT EXISTS `project_snapshots` (`id` TEXT NOT NULL, `projectId` TEXT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `timestampMs` INTEGER NOT NULL, `sceneCount` INTEGER NOT NULL, `stateJson` TEXT NOT NULL, PRIMARY KEY(`id`))",
            columns = listOf(
                ColumnSpec("id", "TEXT", true, "''"),
                ColumnSpec("projectId", "TEXT", true, "''"),
                ColumnSpec("title", "TEXT", true, "''"),
                ColumnSpec("description", "TEXT", true, "''"),
                ColumnSpec("timestampMs", "INTEGER", true, "0"),
                ColumnSpec("sceneCount", "INTEGER", true, "0"),
                ColumnSpec("stateJson", "TEXT", true, "''")
            )
        ),
        TableSpec(
            name = "character_profiles",
            createSql = "CREATE TABLE IF NOT EXISTS `character_profiles` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `role` TEXT NOT NULL, `description` TEXT NOT NULL, `appearance` TEXT NOT NULL, `clothing` TEXT NOT NULL, `hair` TEXT NOT NULL, `skinTone` TEXT NOT NULL, `personality` TEXT NOT NULL, `voiceProfileId` TEXT NOT NULL, `ageRange` TEXT NOT NULL, `referenceImageUri` TEXT NOT NULL, `colorIdentity` TEXT NOT NULL, `isLocked` INTEGER NOT NULL, `updatedTimestampMs` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            columns = listOf(
                ColumnSpec("id", "TEXT", true, "''"),
                ColumnSpec("name", "TEXT", true, "''"),
                ColumnSpec("role", "TEXT", true, "''"),
                ColumnSpec("description", "TEXT", true, "''"),
                ColumnSpec("appearance", "TEXT", true, "''"),
                ColumnSpec("clothing", "TEXT", true, "''"),
                ColumnSpec("hair", "TEXT", true, "''"),
                ColumnSpec("skinTone", "TEXT", true, "''"),
                ColumnSpec("personality", "TEXT", true, "''"),
                ColumnSpec("voiceProfileId", "TEXT", true, "''"),
                ColumnSpec("ageRange", "TEXT", true, "''"),
                ColumnSpec("referenceImageUri", "TEXT", true, "''"),
                ColumnSpec("colorIdentity", "TEXT", true, "''"),
                ColumnSpec("isLocked", "INTEGER", true, "0"),
                ColumnSpec("updatedTimestampMs", "INTEGER", true, "0")
            )
        ),
        TableSpec(
            name = "director_projects",
            createSql = "CREATE TABLE IF NOT EXISTS `director_projects` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `concept` TEXT NOT NULL, `genre` TEXT NOT NULL, `platformName` TEXT NOT NULL, `visualStyleName` TEXT NOT NULL, `durationSeconds` INTEGER NOT NULL, `sceneCount` INTEGER NOT NULL, `fullPlanJson` TEXT NOT NULL, `lastModifiedMs` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            columns = listOf(
                ColumnSpec("id", "TEXT", true, "''"),
                ColumnSpec("title", "TEXT", true, "''"),
                ColumnSpec("concept", "TEXT", true, "''"),
                ColumnSpec("genre", "TEXT", true, "''"),
                ColumnSpec("platformName", "TEXT", true, "''"),
                ColumnSpec("visualStyleName", "TEXT", true, "''"),
                ColumnSpec("durationSeconds", "INTEGER", true, "0"),
                ColumnSpec("sceneCount", "INTEGER", true, "0"),
                ColumnSpec("fullPlanJson", "TEXT", true, "''"),
                ColumnSpec("lastModifiedMs", "INTEGER", true, "0")
            )
        ),
        TableSpec(
            name = "production_shots",
            createSql = "CREATE TABLE IF NOT EXISTS `production_shots` (`shotId` TEXT NOT NULL, `projectId` TEXT NOT NULL, `sceneId` TEXT NOT NULL, `sceneNumber` INTEGER NOT NULL, `shotNumber` INTEGER NOT NULL, `shotType` TEXT NOT NULL, `cameraMovement` TEXT NOT NULL, `lens` TEXT NOT NULL, `aperture` TEXT NOT NULL, `durationSeconds` REAL NOT NULL, `visualPrompt` TEXT NOT NULL, `negativePrompt` TEXT NOT NULL, `characterIdsJson` TEXT NOT NULL, `environmentProfileId` TEXT NOT NULL, `styleProfileId` TEXT NOT NULL, `audioCue` TEXT NOT NULL, `beatMarkerMs` INTEGER NOT NULL, `status` TEXT NOT NULL, `takeCount` INTEGER NOT NULL, `approvedTakeId` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`shotId`))",
            columns = listOf(
                ColumnSpec("shotId", "TEXT", true, "''"),
                ColumnSpec("projectId", "TEXT", true, "''"),
                ColumnSpec("sceneId", "TEXT", true, "''"),
                ColumnSpec("sceneNumber", "INTEGER", true, "0"),
                ColumnSpec("shotNumber", "INTEGER", true, "0"),
                ColumnSpec("shotType", "TEXT", true, "''"),
                ColumnSpec("cameraMovement", "TEXT", true, "''"),
                ColumnSpec("lens", "TEXT", true, "''"),
                ColumnSpec("aperture", "TEXT", true, "''"),
                ColumnSpec("durationSeconds", "REAL", true, "0.0"),
                ColumnSpec("visualPrompt", "TEXT", true, "''"),
                ColumnSpec("negativePrompt", "TEXT", true, "''"),
                ColumnSpec("characterIdsJson", "TEXT", true, "''"),
                ColumnSpec("environmentProfileId", "TEXT", true, "''"),
                ColumnSpec("styleProfileId", "TEXT", true, "''"),
                ColumnSpec("audioCue", "TEXT", true, "''"),
                ColumnSpec("beatMarkerMs", "INTEGER", true, "0"),
                ColumnSpec("status", "TEXT", true, "''"),
                ColumnSpec("takeCount", "INTEGER", true, "0"),
                ColumnSpec("approvedTakeId", "TEXT", false, "NULL"),
                ColumnSpec("createdAt", "INTEGER", true, "0"),
                ColumnSpec("updatedAt", "INTEGER", true, "0")
            )
        ),
        TableSpec(
            name = "production_takes",
            createSql = "CREATE TABLE IF NOT EXISTS `production_takes` (`takeId` TEXT NOT NULL, `shotId` TEXT NOT NULL, `takeLabel` TEXT NOT NULL, `provider` TEXT NOT NULL, `model` TEXT NOT NULL, `mediaUri` TEXT NOT NULL, `mediaSourceType` TEXT NOT NULL, `durationSeconds` REAL NOT NULL, `resolution` TEXT NOT NULL, `codec` TEXT NOT NULL, `generationStatus` TEXT NOT NULL, `validationStatus` TEXT NOT NULL, `directorScore` INTEGER NOT NULL, `reviewStatus` TEXT NOT NULL, `reviewNotes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`takeId`))",
            columns = listOf(
                ColumnSpec("takeId", "TEXT", true, "''"),
                ColumnSpec("shotId", "TEXT", true, "''"),
                ColumnSpec("takeLabel", "TEXT", true, "''"),
                ColumnSpec("provider", "TEXT", true, "''"),
                ColumnSpec("model", "TEXT", true, "''"),
                ColumnSpec("mediaUri", "TEXT", true, "''"),
                ColumnSpec("mediaSourceType", "TEXT", true, "''"),
                ColumnSpec("durationSeconds", "REAL", true, "0.0"),
                ColumnSpec("resolution", "TEXT", true, "''"),
                ColumnSpec("codec", "TEXT", true, "''"),
                ColumnSpec("generationStatus", "TEXT", true, "''"),
                ColumnSpec("validationStatus", "TEXT", true, "''"),
                ColumnSpec("directorScore", "INTEGER", true, "0"),
                ColumnSpec("reviewStatus", "TEXT", true, "''"),
                ColumnSpec("reviewNotes", "TEXT", true, "''"),
                ColumnSpec("createdAt", "INTEGER", true, "0")
            )
        ),
        TableSpec(
            name = "environment_profiles",
            createSql = "CREATE TABLE IF NOT EXISTS `environment_profiles` (`id` TEXT NOT NULL, `sceneId` TEXT NOT NULL, `locationName` TEXT NOT NULL, `architecture` TEXT NOT NULL, `weather` TEXT NOT NULL, `timeOfDay` TEXT NOT NULL, `lightingDirection` TEXT NOT NULL, `colorPaletteHex` TEXT NOT NULL, `backgroundElements` TEXT NOT NULL, `atmosphere` TEXT NOT NULL, `cameraLanguage` TEXT NOT NULL, PRIMARY KEY(`id`))",
            columns = listOf(
                ColumnSpec("id", "TEXT", true, "''"),
                ColumnSpec("sceneId", "TEXT", true, "''"),
                ColumnSpec("locationName", "TEXT", true, "''"),
                ColumnSpec("architecture", "TEXT", true, "''"),
                ColumnSpec("weather", "TEXT", true, "''"),
                ColumnSpec("timeOfDay", "TEXT", true, "''"),
                ColumnSpec("lightingDirection", "TEXT", true, "''"),
                ColumnSpec("colorPaletteHex", "TEXT", true, "''"),
                ColumnSpec("backgroundElements", "TEXT", true, "''"),
                ColumnSpec("atmosphere", "TEXT", true, "''"),
                ColumnSpec("cameraLanguage", "TEXT", true, "''")
            )
        ),
        TableSpec(
            name = "director_notes",
            createSql = "CREATE TABLE IF NOT EXISTS `director_notes` (`id` TEXT NOT NULL, `targetType` TEXT NOT NULL, `targetId` TEXT NOT NULL, `noteText` TEXT NOT NULL, `includeInPrompt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            columns = listOf(
                ColumnSpec("id", "TEXT", true, "''"),
                ColumnSpec("targetType", "TEXT", true, "''"),
                ColumnSpec("targetId", "TEXT", true, "''"),
                ColumnSpec("noteText", "TEXT", true, "''"),
                ColumnSpec("includeInPrompt", "INTEGER", true, "0"),
                ColumnSpec("createdAt", "INTEGER", true, "0")
            )
        ),
        TableSpec(
            name = "final_cut_reviews",
            createSql = "CREATE TABLE IF NOT EXISTS `final_cut_reviews` (`id` TEXT NOT NULL, `projectId` TEXT NOT NULL, `overallStatus` TEXT NOT NULL, `overallScore` INTEGER NOT NULL, `analysisMode` TEXT NOT NULL, `totalIssues` INTEGER NOT NULL, `issuesJson` TEXT NOT NULL, `storyAuditSummary` TEXT NOT NULL, `visualContinuitySummary` TEXT NOT NULL, `pacingSummary` TEXT NOT NULL, `audioMasterSummary` TEXT NOT NULL, `dialogueSyncSummary` TEXT NOT NULL, `platformComplianceSummary` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            columns = listOf(
                ColumnSpec("id", "TEXT", true, "''"),
                ColumnSpec("projectId", "TEXT", true, "''"),
                ColumnSpec("overallStatus", "TEXT", true, "''"),
                ColumnSpec("overallScore", "INTEGER", true, "0"),
                ColumnSpec("analysisMode", "TEXT", true, "''"),
                ColumnSpec("totalIssues", "INTEGER", true, "0"),
                ColumnSpec("issuesJson", "TEXT", true, "''"),
                ColumnSpec("storyAuditSummary", "TEXT", true, "''"),
                ColumnSpec("visualContinuitySummary", "TEXT", true, "''"),
                ColumnSpec("pacingSummary", "TEXT", true, "''"),
                ColumnSpec("audioMasterSummary", "TEXT", true, "''"),
                ColumnSpec("dialogueSyncSummary", "TEXT", true, "''"),
                ColumnSpec("platformComplianceSummary", "TEXT", true, "''"),
                ColumnSpec("timestamp", "INTEGER", true, "0")
            )
        ),
        TableSpec(
            name = "final_cut_variants",
            createSql = "CREATE TABLE IF NOT EXISTS `final_cut_variants` (`id` TEXT NOT NULL, `projectId` TEXT NOT NULL, `variantType` TEXT NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL, `estimatedDurationSeconds` REAL NOT NULL, `sourceSnapshotId` TEXT NOT NULL, `shotOrderJson` TEXT NOT NULL, `trimOperationsJson` TEXT NOT NULL, `transitionOperationsJson` TEXT NOT NULL, `audioOperationsJson` TEXT NOT NULL, `captionOperationsJson` TEXT NOT NULL, `platformTarget` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            columns = listOf(
                ColumnSpec("id", "TEXT", true, "''"),
                ColumnSpec("projectId", "TEXT", true, "''"),
                ColumnSpec("variantType", "TEXT", true, "''"),
                ColumnSpec("name", "TEXT", true, "''"),
                ColumnSpec("description", "TEXT", true, "''"),
                ColumnSpec("estimatedDurationSeconds", "REAL", true, "0.0"),
                ColumnSpec("sourceSnapshotId", "TEXT", true, "''"),
                ColumnSpec("shotOrderJson", "TEXT", true, "''"),
                ColumnSpec("trimOperationsJson", "TEXT", true, "''"),
                ColumnSpec("transitionOperationsJson", "TEXT", true, "''"),
                ColumnSpec("audioOperationsJson", "TEXT", true, "''"),
                ColumnSpec("captionOperationsJson", "TEXT", true, "''"),
                ColumnSpec("platformTarget", "TEXT", true, "''"),
                ColumnSpec("createdAt", "INTEGER", true, "0")
            )
        ),
        TableSpec(
            name = "final_cut_operations",
            createSql = "CREATE TABLE IF NOT EXISTS `final_cut_operations` (`id` TEXT NOT NULL, `projectId` TEXT NOT NULL, `operationType` TEXT NOT NULL, `targetTrack` TEXT NOT NULL, `targetElementId` TEXT NOT NULL, `payloadJson` TEXT NOT NULL, `isApplied` INTEGER NOT NULL, `appliedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            columns = listOf(
                ColumnSpec("id", "TEXT", true, "''"),
                ColumnSpec("projectId", "TEXT", true, "''"),
                ColumnSpec("operationType", "TEXT", true, "''"),
                ColumnSpec("targetTrack", "TEXT", true, "''"),
                ColumnSpec("targetElementId", "TEXT", true, "''"),
                ColumnSpec("payloadJson", "TEXT", true, "''"),
                ColumnSpec("isApplied", "INTEGER", true, "0"),
                ColumnSpec("appliedAt", "INTEGER", true, "0")
            )
        ),
        TableSpec(
            name = "final_production_reports",
            createSql = "CREATE TABLE IF NOT EXISTS `final_production_reports` (`id` TEXT NOT NULL, `projectId` TEXT NOT NULL, `projectName` TEXT NOT NULL, `totalScenes` INTEGER NOT NULL, `totalShots` INTEGER NOT NULL, `approvedTakes` INTEGER NOT NULL, `rejectedTakes` INTEGER NOT NULL, `finalDurationSeconds` REAL NOT NULL, `audioStatus` TEXT NOT NULL, `captionStatus` TEXT NOT NULL, `continuityStatus` TEXT NOT NULL, `platformStatus` TEXT NOT NULL, `qualityGateStatus` TEXT NOT NULL, `warningsJson` TEXT NOT NULL, `recommendationsJson` TEXT NOT NULL, `snapshotId` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            columns = listOf(
                ColumnSpec("id", "TEXT", true, "''"),
                ColumnSpec("projectId", "TEXT", true, "''"),
                ColumnSpec("projectName", "TEXT", true, "''"),
                ColumnSpec("totalScenes", "INTEGER", true, "0"),
                ColumnSpec("totalShots", "INTEGER", true, "0"),
                ColumnSpec("approvedTakes", "INTEGER", true, "0"),
                ColumnSpec("rejectedTakes", "INTEGER", true, "0"),
                ColumnSpec("finalDurationSeconds", "REAL", true, "0.0"),
                ColumnSpec("audioStatus", "TEXT", true, "''"),
                ColumnSpec("captionStatus", "TEXT", true, "''"),
                ColumnSpec("continuityStatus", "TEXT", true, "''"),
                ColumnSpec("platformStatus", "TEXT", true, "''"),
                ColumnSpec("qualityGateStatus", "TEXT", true, "''"),
                ColumnSpec("warningsJson", "TEXT", true, "''"),
                ColumnSpec("recommendationsJson", "TEXT", true, "''"),
                ColumnSpec("snapshotId", "TEXT", true, "''"),
                ColumnSpec("timestamp", "INTEGER", true, "0")
            )
        )
    )

    internal fun ensureV6Schema(db: SupportSQLiteDatabase) {
        V6_TABLES.forEach { table ->
            db.execSQL(table.createSql)
            val existingColumns = queryExistingColumns(db, table.name)
            table.columns.forEach { col ->
                if (!existingColumns.contains(col.name)) {
                    val nullability = if (col.notNull) "NOT NULL DEFAULT ${col.defaultSql}" else "DEFAULT ${col.defaultSql}"
                    db.execSQL("ALTER TABLE `${table.name}` ADD COLUMN `${col.name}` ${col.sqlType} $nullability")
                }
            }
        }
    }

    private fun queryExistingColumns(db: SupportSQLiteDatabase, tableName: String): Set<String> {
        val cols = mutableSetOf<String>()
        db.query("PRAGMA table_info(`$tableName`)").use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (nameIdx >= 0) {
                    cols.add(cursor.getString(nameIdx))
                }
            }
        }
        return cols
    }

    private fun nonDestructiveMigration(from: Int, to: Int): Migration =
        object : Migration(from, to) {
            override fun migrate(db: SupportSQLiteDatabase) {
                ensureV6Schema(db)
            }
        }

    internal fun ensureV7CricketSchema(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `cricket_matches` (`matchId` TEXT NOT NULL, `matchTitle` TEXT NOT NULL, `teamHome` TEXT NOT NULL, `teamAway` TEXT NOT NULL, `matchDate` TEXT NOT NULL, `formatName` TEXT NOT NULL, `venue` TEXT NOT NULL, `matchTypeName` TEXT NOT NULL, `primaryMediaUri` TEXT NOT NULL, `videoSourcesJson` TEXT NOT NULL, `playerIdsJson` TEXT NOT NULL, `analysisNotes` TEXT NOT NULL, `createdAtMs` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`matchId`))"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `cricket_players` (`playerId` TEXT NOT NULL, `matchId` TEXT, `playerName` TEXT NOT NULL, `roleName` TEXT NOT NULL, `battingStyle` TEXT NOT NULL, `bowlingStyle` TEXT NOT NULL, `avatarUri` TEXT NOT NULL, `notes` TEXT NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`playerId`), FOREIGN KEY(`matchId`) REFERENCES `cricket_matches`(`matchId`) ON UPDATE NO ACTION ON DELETE SET NULL )"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_cricket_players_matchId` ON `cricket_players` (`matchId`)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `cricket_analysis_sessions` (`sessionId` TEXT NOT NULL, `matchId` TEXT NOT NULL, `playerId` TEXT, `discipline` TEXT NOT NULL, `sessionTitle` TEXT NOT NULL, `primaryMediaUri` TEXT NOT NULL, `comparisonMediaUri` TEXT NOT NULL, `classificationOrAction` TEXT NOT NULL, `configJson` TEXT NOT NULL, `calibrationJson` TEXT NOT NULL, `manualObservationsJson` TEXT NOT NULL, `bookmarksJson` TEXT NOT NULL, `coachNotes` TEXT NOT NULL, `createdAtMs` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`sessionId`), FOREIGN KEY(`matchId`) REFERENCES `cricket_matches`(`matchId`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`playerId`) REFERENCES `cricket_players`(`playerId`) ON UPDATE NO ACTION ON DELETE SET NULL )"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_cricket_analysis_sessions_matchId` ON `cricket_analysis_sessions` (`matchId`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_cricket_analysis_sessions_playerId` ON `cricket_analysis_sessions` (`playerId`)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `cricket_annotations` (`annotationId` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `timestampMs` INTEGER NOT NULL, `type` TEXT NOT NULL, `label` TEXT NOT NULL, `colorHex` TEXT NOT NULL, `strokeWidth` REAL NOT NULL, `geometryJson` TEXT NOT NULL, `notes` TEXT NOT NULL, PRIMARY KEY(`annotationId`), FOREIGN KEY(`sessionId`) REFERENCES `cricket_analysis_sessions`(`sessionId`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_cricket_annotations_sessionId` ON `cricket_annotations` (`sessionId`)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `cricket_tactical_sessions` (`tacticalId` TEXT NOT NULL, `matchId` TEXT NOT NULL, `fieldersJson` TEXT NOT NULL, `wagonWheelJson` TEXT NOT NULL, `pitchMapJson` TEXT NOT NULL, `matchEventsJson` TEXT NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`tacticalId`), FOREIGN KEY(`matchId`) REFERENCES `cricket_matches`(`matchId`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_cricket_tactical_sessions_matchId` ON `cricket_tactical_sessions` (`matchId`)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `cricket_tracking_sessions` (`trackingId` TEXT NOT NULL, `matchId` TEXT NOT NULL, `mediaUri` TEXT NOT NULL, `trackingMode` TEXT NOT NULL, `playerTracksJson` TEXT NOT NULL, `ballMarksJson` TEXT NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`trackingId`), FOREIGN KEY(`matchId`) REFERENCES `cricket_matches`(`matchId`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_cricket_tracking_sessions_matchId` ON `cricket_tracking_sessions` (`matchId`)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `cricket_broadcast_projects` (`broadcastId` TEXT NOT NULL, `matchId` TEXT NOT NULL, `projectTitle` TEXT NOT NULL, `mediaUri` TEXT NOT NULL, `scoreboardJson` TEXT NOT NULL, `graphicsJson` TEXT NOT NULL, `commentaryJson` TEXT NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`broadcastId`), FOREIGN KEY(`matchId`) REFERENCES `cricket_matches`(`matchId`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_cricket_broadcast_projects_matchId` ON `cricket_broadcast_projects` (`matchId`)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `cricket_export_records` (`exportId` TEXT NOT NULL, `broadcastId` TEXT, `outputUri` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, `resolution` TEXT NOT NULL, `validated` INTEGER NOT NULL, `createdAtMs` INTEGER NOT NULL, PRIMARY KEY(`exportId`), FOREIGN KEY(`broadcastId`) REFERENCES `cricket_broadcast_projects`(`broadcastId`) ON UPDATE NO ACTION ON DELETE SET NULL )"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_cricket_export_records_broadcastId` ON `cricket_export_records` (`broadcastId`)"
        )
    }

    val MIGRATION_1_6: Migration = nonDestructiveMigration(1, 6)
    val MIGRATION_2_6: Migration = nonDestructiveMigration(2, 6)
    val MIGRATION_3_6: Migration = nonDestructiveMigration(3, 6)
    val MIGRATION_4_6: Migration = nonDestructiveMigration(4, 6)
    val MIGRATION_5_6: Migration = nonDestructiveMigration(5, 6)

    val MIGRATION_6_7: Migration = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            ensureV7CricketSchema(db)
        }
    }

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(
        MIGRATION_1_6,
        MIGRATION_2_6,
        MIGRATION_3_6,
        MIGRATION_4_6,
        MIGRATION_5_6,
        MIGRATION_6_7
    )
}
