package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.domain.model.ProjectBgRemoverConfig
import com.example.domain.model.ProjectCaptionItem
import com.example.domain.model.ProjectCropConfig
import com.example.domain.model.ProjectCutItem
import com.example.domain.model.ProjectFilterConfig
import com.example.domain.model.ProjectKeyframeItem
import com.example.domain.model.ProjectMusicTrack
import com.example.domain.model.ProjectTextOverlay
import com.example.domain.model.TextToVideoProject
import com.example.domain.model.TextToVideoScene
import com.example.domain.model.TtvAspectRatio
import com.example.domain.model.TtvProjectStatus
import com.example.domain.model.VideoVisualStyle
import com.example.domain.model.VisionCutProjectData
import com.example.domain.repository.RepositoryResult
import com.example.domain.repository.VisionCutRepository
import com.example.engine.ProjectFileManager
import com.example.engine.TextToVideoEngine
import com.example.engine.VideoAssemblyEngine
import com.example.ui.screens.TextToVideoScreen
import com.example.ui.theme.VisionCutTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase19Step4Test {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: VisionCutRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = AppDatabase.getDatabase(context)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
        cleanStorage()
        repository = VisionCutRepository(context)
    }

    @After
    fun tearDown() {
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
        cleanStorage()
    }

    private fun cleanStorage() {
        ProjectFileManager.getAllowedProjectsDirs(context).forEach { dir ->
            if (dir.exists()) dir.deleteRecursively()
        }
        val thumbDir = ProjectFileManager.getThumbnailsDir(context)
        if (thumbDir.exists()) thumbDir.deleteRecursively()
    }

    @Test
    fun `relink primary video invalidates stale thumbnail and preserves edits and metadata`() = runBlocking {
        val thumbDir = ProjectFileManager.getThumbnailsDir(context)
        val staleThumb = File(thumbDir, "thumb_proj_relink_1.jpg").apply { writeText("old-thumb-bytes") }
        assertTrue(staleThumb.exists())

        val newVideoFile = File(context.cacheDir, "relinked_video.mp4").apply { writeText("new-video-bytes") }
        val original = VisionCutProjectData(
            id = "proj_relink_1",
            name = "My Edited Reel",
            createdTimeMs = 1_700_000_000_000L,
            lastModifiedMs = 1_700_000_005_000L,
            videoUri = "file:///missing/old_video.mp4",
            videoName = "old_video.mp4",
            videoDurationMs = 10_000L,
            projectDuration = 10f,
            playheadPositionMs = 3_500L,
            musicUri = "content://audio/track1",
            cuts = listOf(ProjectCutItem("cut1", 1000L, 5000L, "Main Clip")),
            crop = ProjectCropConfig(ratio = "16:9", rectWidth = 0.85f),
            speed = 1.75f,
            filters = ProjectFilterConfig(filterName = "Teal & Orange", contrast = 1.2f),
            text = listOf(ProjectTextOverlay("txt1", "Chapter One", 0L, 4000L)),
            keyframes = listOf(ProjectKeyframeItem(1200L, scale = 1.3f, rotation = 15f)),
            captions = listOf(ProjectCaptionItem("cap1", 0L, 2000L, "Hello World")),
            music = listOf(ProjectMusicTrack("m1", "Score", "content://audio/track1", volume = 0.6f)),
            bgRemover = ProjectBgRemoverConfig(enabled = true, mode = "blur", blurAmount = 40),
            thumbnailPath = staleThumb.absolutePath
        )

        val initialFile = ProjectFileManager.saveProject(context, original)
        val savedBeforeRelink = ProjectFileManager.loadProjectFromFile(initialFile)!!
        assertEquals(staleThumb.absolutePath, savedBeforeRelink.thumbnailPath)

        val updated = ProjectFileManager.replacePrimaryVideoAndSave(
            context = context,
            project = savedBeforeRelink,
            newVideoUri = Uri.fromFile(newVideoFile).toString(),
            newVideoName = "relinked_video.mp4",
            newVideoDurationMs = 24_500L
        )

        // Old unreferenced stale thumbnail is removed & cleared (not kept stale)
        assertFalse("Unreferenced stale thumbnail should be removed", staleThumb.exists())
        assertEquals("", updated.thumbnailPath)
        assertEquals(initialFile.canonicalPath, File(updated.filePath).canonicalPath)

        // Primary media & duration updated; all edits & metadata preserved
        assertEquals("proj_relink_1", updated.id)
        assertEquals("My Edited Reel", updated.name)
        assertEquals(Uri.fromFile(newVideoFile).toString(), updated.videoUri)
        assertEquals("relinked_video.mp4", updated.videoName)
        assertEquals(24_500L, updated.videoDurationMs)
        assertEquals(3_500L, updated.playheadPositionMs)
        assertEquals(1.75f, updated.speed, 0.001f)
        assertEquals("16:9", updated.crop.ratio)
        assertEquals("Teal & Orange", updated.filters.filterName)
        assertEquals(1, updated.cuts.size)
        assertEquals(1, updated.text.size)
        assertEquals(1, updated.keyframes.size)
        assertEquals(1, updated.captions.size)
        assertEquals(1, updated.music.size)
        assertTrue(updated.bgRemover.enabled)

        if (newVideoFile.exists()) newVideoFile.delete()
    }

    @Test
    fun `relink does not delete thumbnail referenced by another project`() = runBlocking {
        val thumbDir = ProjectFileManager.getThumbnailsDir(context)
        val sharedThumb = File(thumbDir, "thumb_shared_legacy.jpg").apply { writeText("shared-thumb") }
        assertTrue(sharedThumb.exists())

        val otherProj = VisionCutProjectData(
            id = "proj_other",
            name = "Other Project",
            createdTimeMs = 1000L,
            lastModifiedMs = 2000L,
            videoUri = "",
            videoDurationMs = 5000L,
            thumbnailPath = sharedThumb.absolutePath
        )
        val targetProj = VisionCutProjectData(
            id = "proj_target",
            name = "Target Project",
            createdTimeMs = 1000L,
            lastModifiedMs = 3000L,
            videoUri = "file:///missing/v1.mp4",
            videoDurationMs = 5000L,
            thumbnailPath = sharedThumb.absolutePath
        )
        ProjectFileManager.saveProject(context, otherProj)
        val savedTargetFile = ProjectFileManager.saveProject(context, targetProj)
        val loadedTarget = ProjectFileManager.loadProjectFromFile(savedTargetFile)!!

        // Also ensure Room-only sibling reference protects thumbnail
        val roomOnlyThumb = File(thumbDir, "thumb_room_shared.jpg").apply { writeText("room-shared") }
        db.projectDao().insertProject(
            com.example.domain.db.ProjectEntity(
                id = "room_other",
                title = "Room Sibling",
                durationSeconds = 5f,
                thumbnailUri = roomOnlyThumb.absolutePath
            )
        )

        val relinked = ProjectFileManager.replacePrimaryVideoAndSave(
            context = context,
            project = loadedTarget,
            newVideoUri = "file:///storage/emulated/0/replacement.mp4",
            newVideoName = "replacement.mp4",
            newVideoDurationMs = 9000L
        )

        assertTrue("Shared thumbnail MUST remain on disk for otherProj", sharedThumb.exists())
        assertEquals("", relinked.thumbnailPath)

        val repoRefs = (repository.listAllProjects(includeAutoSavedDrafts = true) as RepositoryResult.Success).data
            .filter { it.id != "proj_target" && it.thumbnailPath.isNotBlank() }
            .map { it.thumbnailPath }
            .toSet()
        val roomRelinkTarget = VisionCutProjectData(
            id = "proj_room_target",
            name = "Room Target",
            createdTimeMs = 1000L,
            lastModifiedMs = 3000L,
            videoUri = "file:///missing/v2.mp4",
            videoDurationMs = 5000L,
            thumbnailPath = roomOnlyThumb.absolutePath
        )
        ProjectFileManager.replacePrimaryVideoAndSave(
            context = context,
            project = roomRelinkTarget,
            newVideoUri = "file:///storage/emulated/0/replacement2.mp4",
            newVideoName = "replacement2.mp4",
            newVideoDurationMs = 9000L,
            additionalReferencedThumbnailPaths = repoRefs
        )
        assertTrue("Room-only sibling thumbnail MUST remain preserved", roomOnlyThumb.exists())

        val listedOther = ProjectFileManager.listSavedProjects(context).first { it.id == "proj_other" }
        assertEquals(sharedThumb.absolutePath, listedOther.thumbnailPath)
    }

    @Test
    fun `VideoAssemblyEngine omits missing bundled score_dawn_of_triumph URI cleanly`() = runBlocking {
        val ttvProject = TextToVideoProject(
            id = "ttv_asm_1",
            title = "Assembly Check",
            rawPrompt = "Ocean cliffs at sunrise",
            visualStyle = VideoVisualStyle.DOCUMENTARY,
            aspectRatio = TtvAspectRatio.LANDSCAPE_16_9,
            scenes = listOf(
                TextToVideoScene(
                    sceneNumber = 1,
                    durationSeconds = 5f,
                    visualDescription = "Waves crash",
                    narrationText = "Dawn breaks over the ocean.",
                    generatedMediaUri = "file:///tmp/scene_1.mp4",
                    isVisualReady = true
                )
            )
        )

        val assembled = VideoAssemblyEngine(context).assembleVideoProject(ttvProject)
        assertFalse(
            "Must not emit broken score_dawn_of_triumph resource URI",
            assembled.musicUri.contains("score_dawn_of_triumph")
        )
        assertEquals("", assembled.musicUri)
        assertEquals("ttv_asm_1", assembled.id)
        assertEquals("Assembly Check", assembled.name)
        assertEquals("16:9", assembled.crop.ratio)
        assertEquals(1, assembled.cuts.size)
        assertEquals(1, assembled.captions.size)
        assertEquals("file:///tmp/scene_1.mp4", assembled.videoUri)
    }

    @Test
    fun `TextToVideoScreen loads existing project by ID without initializing default or duplicating DB rows`() {
        val savedProject = TextToVideoProject(
            id = "ttv_existing_99",
            title = "Neon Horizon",
            rawPrompt = "A netrunner traverses a rain-soaked neon rooftop.",
            visualStyle = VideoVisualStyle.CYBERPUNK,
            aspectRatio = TtvAspectRatio.LANDSCAPE_16_9,
            status = TtvProjectStatus.DRAFT,
            scenes = listOf(
                TextToVideoScene(
                    sceneNumber = 1,
                    durationSeconds = 4.5f,
                    visualDescription = "Neon alley establishing shot",
                    narrationText = "City lights flicker in the midnight rain."
                ),
                TextToVideoScene(
                    sceneNumber = 2,
                    durationSeconds = 5.0f,
                    visualDescription = "Rooftop sprint",
                    narrationText = "Every second counts above sector seven."
                )
            )
        )

        runBlocking {
            val saveRes = repository.saveTextToVideoProject(savedProject)
            assertTrue(saveRes is RepositoryResult.Success)
        }

        composeTestRule.setContent {
            VisionCutTheme {
                TextToVideoScreen(
                    onBack = {},
                    onOpenTimeline = {},
                    onExportVideo = {},
                    initialProjectId = "ttv_existing_99"
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule
                .onAllNodesWithText("16:9 • Cyberpunk Neo-Tokyo • 2 Scenes", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.onNodeWithText("16:9 • Cyberpunk Neo-Tokyo • 2 Scenes", substring = true).assertIsDisplayed()

        // Confirm loaded title, prompt, narration & zero duplicate DB rows
        runBlocking {
            val loadedRes = TextToVideoEngine(context).loadExistingProject("ttv_existing_99") as RepositoryResult.Success
            assertNotNull(loadedRes.data)
            assertEquals("Neon Horizon", loadedRes.data!!.title)
            assertEquals("A netrunner traverses a rain-soaked neon rooftop.", loadedRes.data!!.rawPrompt)
            assertEquals(VideoVisualStyle.CYBERPUNK, loadedRes.data!!.visualStyle)
            assertEquals(TtvAspectRatio.LANDSCAPE_16_9, loadedRes.data!!.aspectRatio)
            assertEquals(2, loadedRes.data!!.scenes.size)
            assertEquals("City lights flicker in the midnight rain.", loadedRes.data!!.scenes[0].narrationText)

            val allRows = db.textToVideoDao().getAllProjects().first()
            assertEquals("Loading by ID must not duplicate rows", 1, allRows.size)
        }
    }

    @Test
    fun `TextToVideoScreen preserves new-project default and restores full saved project on recovery without duplicates`() {
        val interrupted = TextToVideoProject(
            id = "ttv_recoverable_22",
            title = "Saved Documentary",
            rawPrompt = "Exploring ancient redwood forests.",
            visualStyle = VideoVisualStyle.DOCUMENTARY,
            aspectRatio = TtvAspectRatio.SQUARE_1_1,
            status = TtvProjectStatus.DRAFT,
            scenes = listOf(
                TextToVideoScene(sceneNumber = 1, visualDescription = "Redwood canopy", narrationText = "Giants of the mist."),
                TextToVideoScene(sceneNumber = 2, visualDescription = "Forest stream", narrationText = "Silent rivers wind below.")
            )
        )

        runBlocking {
            repository.saveTextToVideoProject(interrupted)
            // Updating same project updates single row cleanly without duplicates
            repository.saveTextToVideoProject(interrupted.copy(rawPrompt = "Exploring ancient coastal redwoods."))
            assertEquals(1, db.textToVideoDao().getAllProjects().first().size)
        }

        composeTestRule.setContent {
            VisionCutTheme {
                TextToVideoScreen(
                    onBack = {},
                    onOpenTimeline = {},
                    onExportVideo = {},
                    initialProjectId = null
                )
            }
        }

        // New project initializes default UI and recovery dialog shows the REAL 2-scene saved project
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule
                .onAllNodesWithText("Unfinished Project Found", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.onNodeWithText("Saved Documentary", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("2 scenes", substring = true).assertIsDisplayed()

        // Restore actual saved project (not a fake 1-scene synthesis)
        composeTestRule.onNodeWithText("RESTORE & CONTINUE").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule
                .onAllNodesWithText("1:1 • Documentary Style • 2 Scenes", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        runBlocking {
            val allRows = db.textToVideoDao().getAllProjects().first()
            assertEquals("Recovery & autosave must not duplicate project rows", 1, allRows.size)
            assertEquals("ttv_recoverable_22", allRows.first().id)
        }
    }
}
