package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.domain.db.DatabaseMigrations
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CricketMigrationV6ToV7Test {

    private fun readSchemaV6TableCreateSqls(): Map<String, String> {
        val candidates = listOf(
            File("schemas/com.example.domain.db.AppDatabase/6.json"),
            File("app/schemas/com.example.domain.db.AppDatabase/6.json")
        )
        val schemaFile = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate exported Room schema 6.json (tried ${candidates.map { it.path }})")
        val root = JsonParser.parseString(schemaFile.readText()).asJsonObject
        val entities = root.getAsJsonObject("database").getAsJsonArray("entities")
        val sqlByTable = linkedMapOf<String, String>()
        entities.forEach { el ->
            val obj = el.asJsonObject
            val tableName = obj.get("tableName").asString
            val createSql = obj.get("createSql").asString.replace("\${TABLE_NAME}", tableName)
            sqlByTable[tableName] = createSql
        }
        return sqlByTable
    }

    private fun cleanupDb(dbFile: File) {
        dbFile.delete()
        File("${dbFile.path}-wal").delete()
        File("${dbFile.path}-shm").delete()
    }

    private fun seedAll16OriginalV6Tables(v6Db: SQLiteDatabase) {
        v6Db.execSQL(
            "INSERT INTO `projects` (`id`, `title`, `durationSeconds`, `lastModifiedMs`, `thumbnailResId`, `thumbnailUri`, `isAutoSavedDraft`, `clipsDataJson`) " +
                "VALUES ('proj_v6', 'Existing StoryForge Edit', 95.5, 1710000000, 0, 'content://thumb/1', 0, '[]')"
        )
        v6Db.execSQL(
            "INSERT INTO `export_history` (`id`, `timestampMs`, `title`, `platformId`, `resolution`, `framerate`, `durationSeconds`, `fileSizeMb`, `fileUri`) " +
                "VALUES ('exp_v6', 1710000002, 'Master Reel', 'youtube', '1080p', '30', 95.5, 48.2, 'file:///export/master.mp4')"
        )
        v6Db.execSQL(
            "INSERT INTO `media_items` (`id`, `name`, `uri`, `mediaType`, `durationMs`, `sizeBytes`, `addedAtMs`) " +
                "VALUES ('media_v6', 'clip.mp4', 'content://video/1', 'VIDEO', 15000, 204800, 1710000001)"
        )
        v6Db.execSQL(
            "INSERT INTO `text_to_video_projects` (`id`, `title`, `rawPrompt`, `categoryName`, `visualStyleName`, `aspectRatioName`, `statusName`, `sceneCount`, `projectJson`, `lastModifiedMs`) " +
                "VALUES ('t2v_v6', 'Story T2V', 'A calm sunrise', 'DRAMA', 'CINEMATIC', 'PORTRAIT_9_16', 'DRAFT', 3, '{}', 1710000003)"
        )
        v6Db.execSQL(
            "INSERT INTO `video_generation_jobs` (`jobId`, `provider`, `sceneId`, `projectId`, `sessionId`, `submittedAt`, `status`, `progress`, `remoteResultUrl`, `localAssetPath`, `errorCode`, `errorMessage`, `retryCount`) " +
                "VALUES ('job_v6', 'local', 'scene_1', 't2v_v6', 'sess_1', 1710000004, 'COMPLETED', 1.0, NULL, '/tmp/out.mp4', NULL, NULL, 0)"
        )
        v6Db.execSQL(
            "INSERT INTO `project_snapshots` (`id`, `projectId`, `title`, `description`, `timestampMs`, `sceneCount`, `stateJson`) " +
                "VALUES ('snap_v6', 'proj_v6', 'v1 Snap', 'Initial save', 1710000005, 4, '{}')"
        )
        v6Db.execSQL(
            "INSERT INTO `character_profiles` (`id`, `name`, `role`, `description`, `appearance`, `clothing`, `hair`, `skinTone`, `personality`, `voiceProfileId`, `ageRange`, `referenceImageUri`, `colorIdentity`, `isLocked`, `updatedTimestampMs`) " +
                "VALUES ('char_v6', 'Asha', 'Lead', 'Heroine', 'Tall', 'Blue coat', 'Dark', 'Warm', 'Calm', 'v1', '20s', '', '#1E88E5', 1, 1710000006)"
        )
        v6Db.execSQL(
            "INSERT INTO `director_projects` (`id`, `title`, `concept`, `genre`, `platformName`, `visualStyleName`, `durationSeconds`, `sceneCount`, `fullPlanJson`, `lastModifiedMs`) " +
                "VALUES ('dir_v6', 'Director Cut', 'Short tale', 'Drama', 'YouTube', 'Film', 60, 5, '{}', 1710000007)"
        )
        v6Db.execSQL(
            "INSERT INTO `production_shots` (`shotId`, `projectId`, `sceneId`, `sceneNumber`, `shotNumber`, `shotType`, `cameraMovement`, `lens`, `aperture`, `durationSeconds`, `visualPrompt`, `negativePrompt`, `characterIdsJson`, `environmentProfileId`, `styleProfileId`, `audioCue`, `beatMarkerMs`, `status`, `takeCount`, `approvedTakeId`, `createdAt`, `updatedAt`) " +
                "VALUES ('shot_v6', 'dir_v6', 'sc_1', 1, 1, 'WIDE', 'STATIC', '35mm', 'f/2.8', 4.5, 'Wide view', '', '[]', 'env_v6', 'sty_1', 'ambient', 0, 'READY', 1, 'take_v6', 1710000008, 1710000009)"
        )
        v6Db.execSQL(
            "INSERT INTO `production_takes` (`takeId`, `shotId`, `takeLabel`, `provider`, `model`, `mediaUri`, `mediaSourceType`, `durationSeconds`, `resolution`, `codec`, `generationStatus`, `validationStatus`, `directorScore`, `reviewStatus`, `reviewNotes`, `createdAt`) " +
                "VALUES ('take_v6', 'shot_v6', 'Take 1', 'local', 'manual', 'file:///t1.mp4', 'IMPORTED', 4.5, '1080p', 'h264', 'DONE', 'VALID', 92, 'APPROVED', 'Sharp focus', 1710000010)"
        )
        v6Db.execSQL(
            "INSERT INTO `environment_profiles` (`id`, `sceneId`, `locationName`, `architecture`, `weather`, `timeOfDay`, `lightingDirection`, `colorPaletteHex`, `backgroundElements`, `atmosphere`, `cameraLanguage`) " +
                "VALUES ('env_v6', 'sc_1', 'Stadium', 'Open bowl', 'Clear', 'Golden Hour', 'Side', '#F59E0B', 'Stands', 'Crisp', 'Natural')"
        )
        v6Db.execSQL(
            "INSERT INTO `director_notes` (`id`, `targetType`, `targetId`, `noteText`, `includeInPrompt`, `createdAt`) " +
                "VALUES ('note_v6', 'SHOT', 'shot_v6', 'Hold two seconds longer', 1, 1710000011)"
        )
        v6Db.execSQL(
            "INSERT INTO `final_cut_reviews` (`id`, `projectId`, `overallStatus`, `overallScore`, `analysisMode`, `totalIssues`, `issuesJson`, `storyAuditSummary`, `visualContinuitySummary`, `pacingSummary`, `audioMasterSummary`, `dialogueSyncSummary`, `platformComplianceSummary`, `timestamp`) " +
                "VALUES ('fcr_v6', 'dir_v6', 'PASS', 90, 'LOCAL', 0, '[]', 'OK', 'OK', 'OK', 'OK', 'OK', 'OK', 1710000012)"
        )
        v6Db.execSQL(
            "INSERT INTO `final_cut_variants` (`id`, `projectId`, `variantType`, `name`, `description`, `estimatedDurationSeconds`, `sourceSnapshotId`, `shotOrderJson`, `trimOperationsJson`, `transitionOperationsJson`, `audioOperationsJson`, `captionOperationsJson`, `platformTarget`, `createdAt`) " +
                "VALUES ('fcv_v6', 'dir_v6', 'SHORT', 'Teaser Cut', '30s edit', 30.0, 'snap_v6', '[]', '[]', '[]', '[]', '[]', 'REELS', 1710000013)"
        )
        v6Db.execSQL(
            "INSERT INTO `final_cut_operations` (`id`, `projectId`, `operationType`, `targetTrack`, `targetElementId`, `payloadJson`, `isApplied`, `appliedAt`) " +
                "VALUES ('fco_v6', 'dir_v6', 'TRIM', 'VIDEO', 'shot_v6', '{}', 1, 1710000014)"
        )
        v6Db.execSQL(
            "INSERT INTO `final_production_reports` (`id`, `projectId`, `projectName`, `totalScenes`, `totalShots`, `approvedTakes`, `rejectedTakes`, `finalDurationSeconds`, `audioStatus`, `captionStatus`, `continuityStatus`, `platformStatus`, `qualityGateStatus`, `warningsJson`, `recommendationsJson`, `snapshotId`, `timestamp`) " +
                "VALUES ('fpr_v6', 'dir_v6', 'Director Cut', 5, 10, 8, 2, 60.0, 'OK', 'OK', 'OK', 'OK', 'PASS', '[]', '[]', 'snap_v6', 1710000015)"
        )
    }

    @Test
    fun `MIGRATION_6_7 upgrades real v6 schema fixture without data loss across all 16 original tables`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "cricket_migration_v6_to_v7_${System.nanoTime()}.db")
        try {
            val v6TableSqls = readSchemaV6TableCreateSqls()
            assertEquals("Expected all 16 pre-existing v6 tables in 6.json", 16, v6TableSqls.size)

            val v6Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
            v6TableSqls.values.forEach { sql -> v6Db.execSQL(sql) }
            seedAll16OriginalV6Tables(v6Db)
            v6Db.version = 6
            v6Db.close()

            val migrated = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .openHelperFactory(FrameworkSQLiteOpenHelperFactory())
                .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
                .allowMainThreadQueries()
                .build()

            val writable = migrated.openHelper.writableDatabase
            assertEquals(7, writable.version)

            // Verify EVERY single one of the 16 original v6 tables retained its exact seeded row
            val expectedByTable = listOf(
                Triple("projects", "id", "proj_v6"),
                Triple("export_history", "id", "exp_v6"),
                Triple("media_items", "id", "media_v6"),
                Triple("text_to_video_projects", "id", "t2v_v6"),
                Triple("video_generation_jobs", "jobId", "job_v6"),
                Triple("project_snapshots", "id", "snap_v6"),
                Triple("character_profiles", "id", "char_v6"),
                Triple("director_projects", "id", "dir_v6"),
                Triple("production_shots", "shotId", "shot_v6"),
                Triple("production_takes", "takeId", "take_v6"),
                Triple("environment_profiles", "id", "env_v6"),
                Triple("director_notes", "id", "note_v6"),
                Triple("final_cut_reviews", "id", "fcr_v6"),
                Triple("final_cut_variants", "id", "fcv_v6"),
                Triple("final_cut_operations", "id", "fco_v6"),
                Triple("final_production_reports", "id", "fpr_v6")
            )
            assertEquals(16, expectedByTable.size)
            expectedByTable.forEach { (table, pkCol, pkVal) ->
                writable.query("SELECT `$pkCol` FROM `$table` WHERE `$pkCol` = '$pkVal'").use { c ->
                    assertTrue("Existing v6 row in '$table' must survive v6->v7 migration", c.moveToFirst())
                    assertEquals(pkVal, c.getString(0))
                }
            }

            // Spot-check key payload fields remain intact
            writable.query("SELECT title, durationSeconds, thumbnailUri FROM projects WHERE id = 'proj_v6'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Existing StoryForge Edit", c.getString(0))
                assertEquals(95.5f, c.getFloat(1), 0.001f)
                assertEquals("content://thumb/1", c.getString(2))
            }
            writable.query("SELECT name, role FROM character_profiles WHERE id = 'char_v6'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Asha", c.getString(0))
                assertEquals("Lead", c.getString(1))
            }
            writable.query("SELECT directorScore, reviewStatus FROM production_takes WHERE takeId = 'take_v6'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(92, c.getInt(0))
                assertEquals("APPROVED", c.getString(1))
            }
            writable.query("SELECT overallScore, qualityGateStatus FROM final_cut_reviews JOIN final_production_reports ON final_cut_reviews.projectId = final_production_reports.projectId").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(90, c.getInt(0))
                assertEquals("PASS", c.getString(1))
            }

            val tables = mutableSetOf<String>()
            writable.query("SELECT name FROM sqlite_master WHERE type='table'").use { c ->
                while (c.moveToNext()) tables.add(c.getString(0))
            }
            val expectedCricketTables = listOf(
                "cricket_matches",
                "cricket_players",
                "cricket_analysis_sessions",
                "cricket_annotations",
                "cricket_tactical_sessions",
                "cricket_tracking_sessions",
                "cricket_broadcast_projects",
                "cricket_export_records"
            )
            expectedCricketTables.forEach { table ->
                assertTrue("Missing Cricket table $table", tables.contains(table))
            }
            v6TableSqls.keys.forEach { table ->
                assertTrue("Missing pre-existing v6 table $table", tables.contains(table))
            }

            val indices = mutableSetOf<String>()
            writable.query("SELECT name FROM sqlite_master WHERE type='index'").use { c ->
                while (c.moveToNext()) indices.add(c.getString(0))
            }
            val expectedIndices = listOf(
                "index_cricket_players_matchId",
                "index_cricket_analysis_sessions_matchId",
                "index_cricket_analysis_sessions_playerId",
                "index_cricket_annotations_sessionId",
                "index_cricket_tactical_sessions_matchId",
                "index_cricket_tracking_sessions_matchId",
                "index_cricket_broadcast_projects_matchId",
                "index_cricket_export_records_broadcastId"
            )
            expectedIndices.forEach { idx ->
                assertTrue("Missing Cricket index $idx", indices.contains(idx))
            }

            migrated.close()
        } finally {
            cleanupDb(dbFile)
        }
    }

    @Test
    fun `migrating from legacy v5 chains through v6 to v7 and preserves existing projects`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "cricket_migration_v5_to_v7_${System.nanoTime()}.db")
        try {
            val legacy = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
            legacy.version = 5
            legacy.execSQL(
                "CREATE TABLE `projects` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `durationSeconds` REAL NOT NULL, `lastModifiedMs` INTEGER NOT NULL, `thumbnailResId` INTEGER NOT NULL, PRIMARY KEY(`id`))"
            )
            legacy.execSQL(
                "INSERT INTO `projects` (`id`, `title`, `durationSeconds`, `lastModifiedMs`, `thumbnailResId`) VALUES ('v5_proj', 'Legacy Video', 18.0, 1700000000, 0)"
            )
            legacy.close()

            val migrated = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .openHelperFactory(FrameworkSQLiteOpenHelperFactory())
                .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
                .allowMainThreadQueries()
                .build()

            val db = migrated.openHelper.writableDatabase
            assertEquals(7, db.version)
            db.query("SELECT id, title FROM projects WHERE id = 'v5_proj'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Legacy Video", c.getString(1))
            }
            db.query("SELECT COUNT(*) FROM cricket_matches").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(0, c.getInt(0))
            }

            migrated.close()
        } finally {
            cleanupDb(dbFile)
        }
    }

    @Test
    fun `foreign keys enforce reject orphan, ON DELETE SET NULL, and ON DELETE CASCADE on migrated v7 DB`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "cricket_fk_check_${System.nanoTime()}.db")
        try {
            val v6Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
            readSchemaV6TableCreateSqls().values.forEach { sql -> v6Db.execSQL(sql) }
            v6Db.version = 6
            v6Db.close()

            val migrated = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .openHelperFactory(FrameworkSQLiteOpenHelperFactory())
                .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
                .allowMainThreadQueries()
                .build()

            val db = migrated.openHelper.writableDatabase
            var failed = false
            try {
                // Inserting analysis session referencing non-existent matchId must fail under FK enforcement
                db.execSQL(
                    "INSERT INTO `cricket_analysis_sessions` (`sessionId`, `matchId`, `playerId`, `discipline`, `sessionTitle`, `primaryMediaUri`, `comparisonMediaUri`, `classificationOrAction`, `configJson`, `calibrationJson`, `manualObservationsJson`, `bookmarksJson`, `coachNotes`, `createdAtMs`, `updatedAtMs`) " +
                        "VALUES ('bad_sess', 'missing_match', NULL, 'BATTING', '', '', '', 'DRIVE', '{}', '{}', '[]', '[]', '', 0, 0)"
                )
            } catch (e: Exception) {
                failed = true
            }
            assertTrue("Foreign key constraint should reject orphan cricket_analysis_sessions row", failed)

            // Seed full match hierarchy
            db.execSQL(
                "INSERT INTO `cricket_matches` (`matchId`, `matchTitle`, `teamHome`, `teamAway`, `matchDate`, `formatName`, `venue`, `matchTypeName`, `primaryMediaUri`, `videoSourcesJson`, `playerIdsJson`, `analysisNotes`, `createdAtMs`, `updatedAtMs`) " +
                    "VALUES ('m1', 'Test Match', 'A', 'B', '2026-01-01', 'T20', 'Ground', 'OFFICIAL', '', '[]', '[]', '', 1, 1)"
            )
            db.execSQL(
                "INSERT INTO `cricket_players` (`playerId`, `matchId`, `playerName`, `roleName`, `battingStyle`, `bowlingStyle`, `avatarUri`, `notes`, `updatedAtMs`) " +
                    "VALUES ('p1', 'm1', 'Player One', 'BATSMAN', 'Right-Handed', 'None', '', '', 1)"
            )
            db.execSQL(
                "INSERT INTO `cricket_analysis_sessions` (`sessionId`, `matchId`, `playerId`, `discipline`, `sessionTitle`, `primaryMediaUri`, `comparisonMediaUri`, `classificationOrAction`, `configJson`, `calibrationJson`, `manualObservationsJson`, `bookmarksJson`, `coachNotes`, `createdAtMs`, `updatedAtMs`) " +
                    "VALUES ('s1', 'm1', 'p1', 'BATTING', 'Net 1', '', '', 'DRIVE', '{}', '{}', '[]', '[]', '', 1, 1)"
            )
            db.execSQL(
                "INSERT INTO `cricket_annotations` (`annotationId`, `sessionId`, `timestampMs`, `type`, `label`, `colorHex`, `strokeWidth`, `geometryJson`, `notes`) " +
                    "VALUES ('a1', 's1', 500, 'Arrow', 'Head', '#00E5FF', 4.0, '{}', 'Keep still')"
            )
            db.execSQL(
                "INSERT INTO `cricket_tactical_sessions` (`tacticalId`, `matchId`, `fieldersJson`, `wagonWheelJson`, `pitchMapJson`, `matchEventsJson`, `updatedAtMs`) " +
                    "VALUES ('t1', 'm1', '[]', '[]', '[]', '[]', 1)"
            )
            db.execSQL(
                "INSERT INTO `cricket_tracking_sessions` (`trackingId`, `matchId`, `mediaUri`, `trackingMode`, `playerTracksJson`, `ballMarksJson`, `updatedAtMs`) " +
                    "VALUES ('tr1', 'm1', '', 'MANUAL', '[]', '[]', 1)"
            )
            db.execSQL(
                "INSERT INTO `cricket_broadcast_projects` (`broadcastId`, `matchId`, `projectTitle`, `mediaUri`, `scoreboardJson`, `graphicsJson`, `commentaryJson`, `updatedAtMs`) " +
                    "VALUES ('b1', 'm1', 'BC', '', '{}', '[]', '[]', 1)"
            )
            db.execSQL(
                "INSERT INTO `cricket_export_records` (`exportId`, `broadcastId`, `outputUri`, `durationMs`, `resolution`, `validated`, `createdAtMs`) " +
                    "VALUES ('e1', 'b1', 'file:///out.mp4', 1000, '1280x720', 1, 1)"
            )

            // Deleting player must SET NULL on analysis_sessions.playerId without deleting session
            db.execSQL("DELETE FROM `cricket_players` WHERE `playerId` = 'p1'")
            db.query("SELECT sessionId, playerId FROM `cricket_analysis_sessions` WHERE sessionId = 's1'").use { c ->
                assertTrue("Session must survive player deletion", c.moveToFirst())
                assertTrue("playerId must become NULL (ON DELETE SET NULL)", c.isNull(1))
            }

            // Deleting match must CASCADE delete dependent session/annotation/tactical/tracking/broadcast rows
            db.execSQL("DELETE FROM `cricket_matches` WHERE `matchId` = 'm1'")
            listOf(
                "cricket_analysis_sessions",
                "cricket_annotations",
                "cricket_tactical_sessions",
                "cricket_tracking_sessions",
                "cricket_broadcast_projects"
            ).forEach { tbl ->
                db.query("SELECT COUNT(*) FROM `$tbl`").use { c ->
                    assertTrue(c.moveToFirst())
                    assertEquals("Expected $tbl to cascade empty on match delete", 0, c.getInt(0))
                }
            }
            // Export record history survives broadcast deletion with broadcastId SET NULL
            db.query("SELECT exportId, broadcastId FROM `cricket_export_records` WHERE exportId = 'e1'").use { c ->
                assertTrue("Export record must survive match/broadcast deletion", c.moveToFirst())
                assertTrue("broadcastId must become NULL (ON DELETE SET NULL)", c.isNull(1))
            }

            migrated.close()
        } finally {
            cleanupDb(dbFile)
        }
    }
}
