package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.domain.db.DatabaseMigrations
import com.example.engine.AutoCaptionEngine
import com.example.ui.components.AIDirectorModal
import com.example.ui.components.CapCutClipSubToolbar
import com.example.ui.theme.VisionCutTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Stage2FoundationRepairTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `DatabaseMigrations upgrades legacy v5 schema to v6 without losing existing projects`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "stage2_migration_test_${System.nanoTime()}.db")
        try {
            // Simulate an older v5 SQLite database missing newer tables & columns
            val legacyDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
            legacyDb.version = 5
            legacyDb.execSQL(
                "CREATE TABLE `projects` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `durationSeconds` REAL NOT NULL, `lastModifiedMs` INTEGER NOT NULL, `thumbnailResId` INTEGER NOT NULL, PRIMARY KEY(`id`))"
            )
            legacyDb.execSQL(
                "INSERT INTO `projects` (`id`, `title`, `durationSeconds`, `lastModifiedMs`, `thumbnailResId`) VALUES ('legacy_1', 'Saved User Project', 42.5, 1700000000, 0)"
            )
            legacyDb.close()

            // Open with Room v7 using non-destructive migrations
            val migrated = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .openHelperFactory(FrameworkSQLiteOpenHelperFactory())
                .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
                .allowMainThreadQueries()
                .build()

            val readable = migrated.openHelper.readableDatabase
            assertEquals(7, readable.version)

            readable.query("SELECT id, title, durationSeconds FROM projects WHERE id = 'legacy_1'").use { cursor ->
                assertTrue("Legacy project row must be preserved across migration", cursor.moveToFirst())
                assertEquals("legacy_1", cursor.getString(0))
                assertEquals("Saved User Project", cursor.getString(1))
                assertEquals(42.5f, cursor.getFloat(2), 0.001f)
            }

            // Confirm pre-existing v6 tables and additive v7 Cricket tables exist
            readable.query("SELECT name FROM sqlite_master WHERE type='table'").use { cursor ->
                val tables = mutableSetOf<String>()
                while (cursor.moveToNext()) {
                    tables.add(cursor.getString(0))
                }
                assertTrue(tables.contains("projects"))
                assertTrue(tables.contains("production_shots"))
                assertTrue(tables.contains("final_production_reports"))
                assertTrue(tables.contains("video_generation_jobs"))
                assertTrue(tables.contains("cricket_matches"))
                assertTrue(tables.contains("cricket_broadcast_projects"))
            }

            migrated.close()
        } finally {
            dbFile.delete()
            File("${dbFile.path}-wal").delete()
            File("${dbFile.path}-shm").delete()
        }
    }

    @Test
    fun `AutoCaptionEngine runs in honest instant template draft mode with StoryForge branding`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(AutoCaptionEngine.IS_TEMPLATE_DRAFT_MODE)

        val progressEvents = mutableListOf<Int>()
        val startMs = System.currentTimeMillis()
        val captions = AutoCaptionEngine.generateCaptions(
            context = context,
            videoUri = null,
            durationMs = 12_000L,
            language = "English",
            onProgress = { progressEvents.add(it) }
        )
        val elapsedMs = System.currentTimeMillis() - startMs

        assertTrue("Draft captions must not be empty", captions.isNotEmpty())
        assertTrue("Progress must reach 100", progressEvents.contains(100))
        assertTrue("Draft generation must not simulate fake delays (took ${elapsedMs}ms)", elapsedMs < 500L)
        assertFalse(
            "Templates must use StoryForge branding instead of VisionCut AI",
            captions.any { it.text.contains("VisionCut", ignoreCase = true) }
        )
    }

    @Test
    fun `CapCutClipSubToolbar exposes Audio Studio and Color buttons and 48dp back target`() {
        var audioClicked = false
        var colorClicked = false

        composeTestRule.setContent {
            VisionCutTheme {
                CapCutClipSubToolbar(
                    onBackToMain = {},
                    onSplitClick = {},
                    onSpeedClick = {},
                    onVolumeClick = {},
                    onCutoutClick = {},
                    onVoiceFxClick = {},
                    onAnimationClick = {},
                    onCropClick = {},
                    onReverseClick = {},
                    onFreezeClick = {},
                    onAiProClick = {},
                    onAudioStudioClick = { audioClicked = true },
                    onColorGradingClick = { colorClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("capcut_clip_back_to_main")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)

        composeTestRule.onNodeWithTag("capcut_clip_audio_studio_btn")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue("Audio Studio callback must fire", audioClicked)

        composeTestRule.onNodeWithTag("capcut_clip_color_grading_btn")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue("Color Grading callback must fire", colorClicked)
    }

    @Test
    fun `AIDirectorModal opens immediately to honest offline preset suggestions with 48dp close target`() {
        composeTestRule.setContent {
            VisionCutTheme {
                AIDirectorModal(
                    isOpen = true,
                    onDismiss = {},
                    onApplyAll = {},
                    onCustomize = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ai_director_modal_surface").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_director_close_btn")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithText("Preset Suggestions (Offline — no video scan)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_director_apply_all_btn").assertIsDisplayed()
    }
}
