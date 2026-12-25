package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.domain.db.ProjectSnapshotEntity
import com.example.domain.model.CameraDirectionType
import com.example.domain.model.CharacterProfile
import com.example.domain.model.DirectorBrief
import com.example.domain.model.MediaSourceType
import com.example.domain.model.PlatformPreset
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
import com.example.engine.AIDirectorPlanningEngine
import com.example.engine.ProjectSnapshotManager
import com.example.engine.SnapshotErrorReason
import com.example.engine.SnapshotResult
import com.example.engine.TextToVideoVersionManager
import com.example.ui.components.VersionHistoryDialog
import com.example.ui.screens.AIDirectorStudioScreen
import com.example.ui.theme.VisionCutTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class Phase19Step6ATest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = AppDatabase.getDatabase(context)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
    }

    @After
    fun tearDown() {
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
    }

    private fun richTtvProject(id: String = "ttv_snap_001"): TextToVideoProject {
        return TextToVideoProject(
            id = id,
            title = "Orbital Odyssey",
            rawPrompt = "An astronaut explores an ancient monolith on Europa.",
            promptCategory = VideoPromptCategory.CINEMATIC,
            visualStyle = VideoVisualStyle.CYBERPUNK,
            aspectRatio = TtvAspectRatio.LANDSCAPE_16_9,
            resolution = "1080p Full HD",
            fps = 60,
            scenes = listOf(
                TextToVideoScene(
                    id = "scene_1",
                    sceneNumber = 1,
                    durationSeconds = 5.5f,
                    title = "Landing",
                    visualDescription = "Shuttle descends onto glowing ice fissures",
                    narrationText = "Beneath the frozen crust, something answered.",
                    cameraDirection = CameraDirectionType.DRONE_SHOT,
                    mediaSourceType = MediaSourceType.REAL_AI_VIDEO,
                    generatedMediaUri = "file:///data/user/0/com.visioncutai.editor/files/ttv_cache/$id/scene_1.mp4",
                    isVisualReady = true
                ),
                TextToVideoScene(
                    id = "scene_2",
                    sceneNumber = 2,
                    durationSeconds = 4.0f,
                    title = "Monolith",
                    visualDescription = "Iridescent black obelisk humming in low gravity",
                    narrationText = "Every pulse rewrote the telemetry logs.",
                    cameraDirection = CameraDirectionType.DOLLY_IN,
                    mediaSourceType = MediaSourceType.AI_IMAGE_MOTION
                )
            ),
            characters = listOf(
                TtvCharacter(id = "char_nova", name = "Commander Nova", appearance = "Visor helmet, white EVA suit")
            ),
            voiceProfile = TtvVoiceProfile(voiceId = "voice_en_f", name = "Elena", speed = 1.1f),
            musicConfig = TtvMusicConfig(mood = "Sci-Fi Wonder", volume = 0.45f, beatSync = true),
            captionStyle = "Cinema Serif",
            status = TtvProjectStatus.READY_FOR_EXPORT,
            timelineDataJson = """{"cuts":[{"id":"c1","startMs":0,"endMs":5500}]}""",
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_009_000L
        )
    }

    @Test
    fun `ttv version manager serializes full project and restores original ID and all fields without fake V1`() = runBlocking {
        val manager = TextToVideoVersionManager(context)

        // No fabricated initial V1 snapshot
        val initialList = manager.getSnapshotsForProject("ttv_snap_001") as SnapshotResult.Success
        assertTrue("Expected zero initial fake snapshots", initialList.data.isEmpty())

        val original = richTtvProject("ttv_snap_001")
        val saveRes = manager.saveNamedVersion(original, "Director Cut V1", "Before re-roll")
        assertTrue(saveRes is SnapshotResult.Success)
        val savedSnap = (saveRes as SnapshotResult.Success).data

        assertNotEquals("{}", savedSnap.projectJson)
        assertNotEquals(original.id, savedSnap.projectJson)
        assertEquals(2, savedSnap.sceneCount)
        assertEquals("Director Cut V1", savedSnap.versionName)

        // Fetch back from Room via new manager instance (verifies real DB durability)
        val reloadedManager = TextToVideoVersionManager(context)
        val fetchedRes = reloadedManager.getSnapshotById(savedSnap.id)
        assertTrue(fetchedRes is SnapshotResult.Success)

        val restoredRes = reloadedManager.restoreSnapshotById(savedSnap.id)
        assertTrue(restoredRes is SnapshotResult.Success)
        val restored = (restoredRes as SnapshotResult.Success).data

        assertEquals(original.id, restored.id)
        assertEquals(original.title, restored.title)
        assertEquals(original.rawPrompt, restored.rawPrompt)
        assertEquals(original.visualStyle, restored.visualStyle)
        assertEquals(original.aspectRatio, restored.aspectRatio)
        assertEquals(original.status, restored.status)
        assertEquals(original.fps, restored.fps)
        assertEquals(original.timelineDataJson, restored.timelineDataJson)
        assertEquals(2, restored.scenes.size)
        assertEquals("Beneath the frozen crust, something answered.", restored.scenes[0].narrationText)
        assertEquals(CameraDirectionType.DRONE_SHOT, restored.scenes[0].cameraDirection)
        assertEquals(1, restored.characters.size)
        assertEquals("Commander Nova", restored.characters[0].name)
        assertEquals("Elena", restored.voiceProfile.name)
        assertEquals("Sci-Fi Wonder", restored.musicConfig.mood)
    }

    @Test
    fun `ttv version manager rejects empty corrupt id-only incompatible and oversized snapshots`() = runBlocking {
        val manager = TextToVideoVersionManager(context, maxSnapshotJsonBytes = 512)

        val cases = listOf(
            "" to SnapshotErrorReason.EMPTY_JSON,
            "   " to SnapshotErrorReason.EMPTY_JSON,
            "ttv_snap_001" to SnapshotErrorReason.CORRUPT_JSON,
            "{not-valid-json" to SnapshotErrorReason.CORRUPT_JSON,
            "{}" to SnapshotErrorReason.INVALID_DATA,
            """{"title":"MissingId","scenes":[]}""" to SnapshotErrorReason.INVALID_DATA,
            """{"id":"p1","title":"NoScenes"}""" to SnapshotErrorReason.INCOMPATIBLE_SCHEMA,
            """{"id":"p1","scenes":[],"visualStyle":"NON_EXISTENT_STYLE"}""" to SnapshotErrorReason.INCOMPATIBLE_SCHEMA,
            """{"projectId":"d1","brief":{"id":"d1"},"storyboardPlan":{"sceneList":[]}}""" to SnapshotErrorReason.INCOMPATIBLE_SCHEMA,
            ("""{"id":"p1","scenes":[],"rawPrompt":"${"x".repeat(800)}"}""" to SnapshotErrorReason.TOO_LARGE)
        )

        cases.forEach { (payload, expectedReason) ->
            val snap = VersionSnapshot(
                id = "bad_snap",
                versionName = "Bad",
                sceneCount = 0,
                projectJson = payload
            )
            val result = manager.restoreSnapshot(snap)
            assertTrue("Expected Error for payload='$payload', got $result", result is SnapshotResult.Error)
            assertEquals("Wrong reason for payload='$payload'", expectedReason, (result as SnapshotResult.Error).reason)
        }
    }

    @Test
    fun `project snapshot manager saves real AI director state and restores cleanly while rejecting invalid inputs`() = runBlocking {
        val manager = ProjectSnapshotManager(context, maxSnapshotJsonBytes = 4096)
        val planningEngine = AIDirectorPlanningEngine(context)

        val brief = DirectorBrief(
            id = "dir_proj_88",
            projectTitle = "Neon Courier",
            concept = "High-speed delivery across flooded Neo-Tokyo rooftops",
            platform = PlatformPreset.YOUTUBE,
            visualStyle = VideoVisualStyle.CYBERPUNK,
            targetDurationSeconds = 45
        )
        val characters = listOf(
            CharacterProfile(
                name = "Kairo",
                role = "Lead Runner",
                description = "Agile courier",
                appearance = "Visor jacket",
                clothing = "Waterproof kevlar",
                hair = "Silver undercut",
                skinTone = "Olive",
                personality = "Fearless"
            )
        )
        val plan = planningEngine.planProject(brief, characters)

        val oversizedCheck = ProjectSnapshotManager(context, maxSnapshotJsonBytes = 128)
        val tooLargeRes = oversizedCheck.saveDirectorSnapshot(
            brief = brief,
            characters = characters,
            storyboardPlan = plan,
            isStyleLocked = false,
            title = "Too Big"
        )
        assertTrue(tooLargeRes is SnapshotResult.Error)
        assertEquals(SnapshotErrorReason.TOO_LARGE, (tooLargeRes as SnapshotResult.Error).reason)

        // Direct saveValidatedSnapshot rejects empty / "{}" / corrupt payloads
        assertEquals(
            SnapshotErrorReason.INVALID_DATA,
            (manager.saveValidatedSnapshot("dir_proj_88", "EmptyObj", "", 0, "{}") as SnapshotResult.Error).reason
        )
        assertEquals(
            SnapshotErrorReason.EMPTY_JSON,
            (manager.saveValidatedSnapshot("dir_proj_88", "Blank", "", 0, "  ") as SnapshotResult.Error).reason
        )
        assertEquals(
            SnapshotErrorReason.CORRUPT_JSON,
            (manager.saveValidatedSnapshot("dir_proj_88", "BadJson", "", 0, "{broken") as SnapshotResult.Error).reason
        )

        // Save real AI Director state
        val bigManager = ProjectSnapshotManager(context, maxSnapshotJsonBytes = 500_000)
        val saveRes = bigManager.saveDirectorSnapshot(
            brief = brief,
            characters = characters,
            storyboardPlan = plan,
            isStyleLocked = false,
            title = "Before Act 2 Rewrite"
        )
        assertTrue(saveRes is SnapshotResult.Success)
        val saved = (saveRes as SnapshotResult.Success).data
        assertNotEquals("{}", saved.stateJson)
        assertTrue(saved.stateJson.contains("Neon Courier"))
        assertTrue(saved.stateJson.contains("Kairo"))
        assertEquals(plan.sceneList.size, saved.sceneCount)

        // Retrieve by ID & restore full state
        val byId = bigManager.getSnapshotById(saved.id)
        assertTrue(byId is SnapshotResult.Success)

        val restoreRes = bigManager.restoreDirectorSnapshot(saved.id)
        assertTrue(restoreRes is SnapshotResult.Success)
        val restored = (restoreRes as SnapshotResult.Success).data
        assertEquals("dir_proj_88", restored.projectId)
        assertEquals("Neon Courier", restored.brief.projectTitle)
        assertEquals(VideoVisualStyle.CYBERPUNK, restored.brief.visualStyle)
        assertFalse(restored.isStyleLocked)
        assertEquals("Kairo", restored.characters.first().name)
        assertEquals(plan.sceneList.size, restored.storyboardPlan.sceneList.size)

        // Incompatible schemaVersion rejected
        val futureErr = bigManager.parseAndValidateDirectorState(
            saved.stateJson.replace("\"schemaVersion\":1", "\"schemaVersion\":99")
        )
        assertTrue(futureErr is SnapshotResult.Error)
        assertEquals(SnapshotErrorReason.INCOMPATIBLE_SCHEMA, (futureErr as SnapshotResult.Error).reason)
    }

    @Test
    fun `snapshot pruning bounds count protects latest valid snapshot and never deletes project media`(): Unit = runBlocking {
        val manager = TextToVideoVersionManager(context, maxSnapshotsPerProject = 3)
        val projectId = "ttv_prune_1"

        // Create a dummy media file referenced by the project to confirm pruning never deletes files
        val mediaDir = File(context.filesDir, "ttv_cache/$projectId").apply { mkdirs() }
        val mediaFile = File(mediaDir, "scene_1.mp4").apply { writeText("video-bytes") }
        val project = richTtvProject(projectId).copy(
            scenes = listOf(
                TextToVideoScene(
                    id = "sc_1",
                    sceneNumber = 1,
                    visualDescription = "Shot 1",
                    narrationText = "Line 1",
                    generatedMediaUri = mediaFile.absolutePath,
                    isVisualReady = true
                )
            )
        )

        val savedSnapshots = mutableListOf<VersionSnapshot>()
        for (i in 1..5) {
            val res = manager.saveNamedVersion(project.copy(title = "Version $i"), "V$i")
            assertTrue(res is SnapshotResult.Success)
            savedSnapshots.add((res as SnapshotResult.Success).data)
        }

        val afterAutoPrune = (manager.getSnapshotsForProject(projectId) as SnapshotResult.Success).data
        assertEquals(3, afterAutoPrune.size)
        val latestSavedId = savedSnapshots.last().id
        assertTrue("Latest valid snapshot must be retained", afterAutoPrune.any { it.id == latestSavedId })

        // Even if a newer corrupt snapshot row is inserted and retention is 1, latest VALID snapshot is protected
        db.projectSnapshotDao().insertSnapshot(
            ProjectSnapshotEntity(
                id = "corrupt_newest",
                projectId = projectId,
                title = "Corrupt Latest",
                description = "",
                timestampMs = System.currentTimeMillis() + 10_000L,
                sceneCount = 0,
                stateJson = "{broken"
            )
        )
        val pruneRes = manager.pruneSnapshotsForProject(projectId, maxRetention = 1)
        assertTrue(pruneRes is SnapshotResult.Success)

        val remainingIds = db.projectSnapshotDao().getSnapshotsForProjectOnce(projectId).map { it.id }
        assertTrue("Latest valid snapshot MUST never be deleted during pruning", latestSavedId in remainingIds)
        assertTrue("Snapshot pruning must NEVER delete project media files", mediaFile.exists())

        mediaDir.deleteRecursively()
    }

    @Test
    fun `version history dialog saves restores and preserves active project when restore fails`() {
        val manager = TextToVideoVersionManager(context)
        val initialProject = richTtvProject("ttv_ui_proj")
        var activeProject by mutableStateOf(initialProject)

        runBlocking {
            // Seed one corrupt snapshot directly into Room to verify failed restore keeps activeProject intact
            db.projectSnapshotDao().insertSnapshot(
                ProjectSnapshotEntity(
                    id = "corrupt_ui_snap",
                    projectId = initialProject.id,
                    title = "Corrupted Checkpoint",
                    description = "Simulated corrupt payload",
                    timestampMs = 1_700_000_000_000L,
                    sceneCount = 2,
                    stateJson = "{not-valid-json"
                )
            )
        }

        composeTestRule.setContent {
            VisionCutTheme {
                VersionHistoryDialog(
                    project = activeProject,
                    versionManager = manager,
                    onDismiss = {},
                    onRestoreSnapshot = { snap ->
                        val res = manager.restoreSnapshot(snap)
                        if (res is SnapshotResult.Success) {
                            activeProject = res.data
                        }
                        res
                    }
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText("Corrupted Checkpoint").fetchSemanticsNodes().isNotEmpty()
        }
        // Fake V1 must NOT exist
        assertTrue(composeTestRule.onAllNodesWithText("V1 (Initial Draft)").fetchSemanticsNodes().isEmpty())

        // Attempt to restore corrupt checkpoint -> must fail cleanly and leave activeProject untouched
        composeTestRule.onNodeWithTag("version_restore_btn_corrupt_ui_snap").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("version_history_error_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("version_history_error_banner").assertIsDisplayed()
        assertEquals("ttv_ui_proj", activeProject.id)
        assertEquals("Orbital Odyssey", activeProject.title)
        assertEquals(2, activeProject.scenes.size)

        // Now save a real valid snapshot via UI button
        composeTestRule.onNodeWithTag("version_history_save_btn").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("version_history_success_banner").fetchSemanticsNodes().isNotEmpty()
        }

        // Mutate activeProject in memory, then restore the real checkpoint
        val validSnap = runBlocking {
            db.projectSnapshotDao().getSnapshotsForProjectOnce(initialProject.id)
                .first { it.id != "corrupt_ui_snap" }
        }
        activeProject = activeProject.copy(title = "Temporarily Overwritten", rawPrompt = "Different prompt", scenes = emptyList())
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("version_restore_btn_${validSnap.id}").performClick()
        composeTestRule.waitForIdle()

        assertEquals("ttv_ui_proj", activeProject.id)
        assertEquals("Orbital Odyssey", activeProject.title)
        assertEquals(2, activeProject.scenes.size)
        assertEquals("An astronaut explores an ancient monolith on Europa.", activeProject.rawPrompt)
    }

    @Test
    fun `ai director studio screen saves real serialized state snapshot instead of empty braces`() {
        composeTestRule.setContent {
            VisionCutTheme {
                AIDirectorStudioScreen(
                    onBack = {},
                    onOpenTimeline = {},
                    onOpenProviderSettings = {},
                    onOpenGenerationQueue = {},
                    onOpenCharacterBible = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("save_snapshot_btn").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("director_snapshot_title_input").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("director_snapshot_title_input").performTextReplacement("Act 1 Milestone")
        composeTestRule.onNodeWithTag("director_snapshot_save_confirm").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("director_snapshot_title_input").fetchSemanticsNodes().isEmpty()
        }

        // Verify stored snapshot in Room contains real Director state, not "{}"
        runBlocking {
            val allDirectors = db.directorProjectDao().getAllDirectorProjects().first()
            // Query directly via SQLite/Room by finding non-empty project_snapshots row via SupportSQLiteDatabase
            val cursor = db.openHelper.readableDatabase.query("SELECT stateJson, title, sceneCount FROM project_snapshots")
            assertTrue("Expected at least 1 saved AI Director snapshot", cursor.moveToFirst())
            val stateJson = cursor.getString(0)
            val title = cursor.getString(1)
            val sceneCount = cursor.getInt(2)
            cursor.close()

            assertEquals("Act 1 Milestone", title)
            assertNotEquals("{}", stateJson.trim())
            assertTrue(stateJson.contains("Cinematic AI Odyssey"))
            assertTrue(stateJson.contains("storyboardPlan"))
            assertTrue(sceneCount > 0)

            val parsed = ProjectSnapshotManager(context).parseAndValidateDirectorState(stateJson)
            assertTrue("Saved AI Director snapshot must pass validation", parsed is SnapshotResult.Success)
            assertEquals(allDirectors.size >= 0, true)
        }
    }
}
