package com.example.domain.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProjectEntity::class,
        ExportHistoryEntity::class,
        MediaItemEntity::class,
        TextToVideoProjectEntity::class,
        VideoGenerationJobEntity::class,
        ProjectSnapshotEntity::class,
        CharacterProfileEntity::class,
        DirectorProjectEntity::class,
        ProductionShotEntity::class,
        ProductionTakeEntity::class,
        EnvironmentProfileEntity::class,
        DirectorNoteEntity::class,
        FinalCutReviewEntity::class,
        FinalCutVariantEntity::class,
        FinalCutOperationEntity::class,
        FinalProductionReportEntity::class,
        CricketMatchEntity::class,
        CricketPlayerEntity::class,
        CricketAnalysisSessionEntity::class,
        CricketAnnotationEntity::class,
        CricketTacticalSessionEntity::class,
        CricketTrackingSessionEntity::class,
        CricketBroadcastProjectEntity::class,
        CricketExportRecordEntity::class
    ],
    version = 7,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun exportHistoryDao(): ExportHistoryDao
    abstract fun mediaDao(): MediaDao
    abstract fun textToVideoDao(): TextToVideoDao
    abstract fun videoGenerationJobDao(): VideoGenerationJobDao
    abstract fun projectSnapshotDao(): ProjectSnapshotDao
    abstract fun characterProfileDao(): CharacterProfileDao
    abstract fun directorProjectDao(): DirectorProjectDao
    abstract fun productionShotDao(): ProductionShotDao
    abstract fun productionTakeDao(): ProductionTakeDao
    abstract fun environmentProfileDao(): EnvironmentProfileDao
    abstract fun directorNoteDao(): DirectorNoteDao
    abstract fun finalCutReviewDao(): FinalCutReviewDao
    abstract fun finalCutVariantDao(): FinalCutVariantDao
    abstract fun finalCutOperationDao(): FinalCutOperationDao
    abstract fun finalProductionReportDao(): FinalProductionReportDao
    abstract fun cricketDao(): CricketDao



    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "visioncut_video_editor.db"
                )
                    .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
