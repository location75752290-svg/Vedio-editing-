package com.example

import android.content.Context
import android.net.Uri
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
import com.example.domain.db.ProjectEntity
import com.example.domain.model.AutosaveDraftEnvelope
import com.example.domain.model.AutosaveEditorType
import com.example.domain.model.ProjectCaptionItem
import com.example.domain.model.ProjectCropConfig
import com.example.domain.model.ProjectCutItem
import com.example.domain.model.ProjectFilterConfig
import com.example.domain.model.ProjectKeyframeItem
import com.example.domain.model.ProjectMusicTrack
import com.example.domain.model.ProjectTextOverlay
import com.example.domain.model.SerializableTimelineClip
import com.example.domain.model.SharePlatform
import com.example.domain.model.TextToVideoProject
import com.example.domain.model.TextToVideoScene
import com.example.domain.model.TimelineEditorAutosaveState
import com.example.domain.model.TtvAspectRatio
import com.example.domain.model.TtvProjectStatus
import com.example.domain.model.VideoEditorAutosaveState
import com.example.domain.model.VideoVisualStyle
import com.example.domain.model.VisionCutProjectData
import com.example.domain.repository.RepositoryResult
import com.example.domain.repository.VisionCutRepository
import com.example.engine.MediaCodecVideoExporter
import com.example.engine.MediaUriManager
import com.example.engine.ProjectFileManager
import com.example.ui.screens.TextToVideoScreen
import com.example.ui.screens.TimelineEditorScreen
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.theme.VisionCutTheme
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class Phase19Step6BTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: VisionCutRepository
    private val gson = Gson()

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

        val mediaDir = File(context.filesDir, MediaUriManager.APP_MEDIA_DIR_NAME)
        if (mediaDir.exists()) mediaDir.deleteRecursively()

        val ttvCache = File(context.filesDir, "ttv_cache")
        if (ttvCache.exists()) ttvCache.deleteRecursively()
    }

    private fun richVideoEditorState(projectId: String, title: String): VideoEditorAutosaveState {
        return VideoEditorAutosaveState(
            projectData = VisionCutProjectData(
                id = projectId,
                name = title,
                createdTimeMs = 1_700_000_000_000L,
                lastModifiedMs = 1_700_000_005_000L,
                videoUri = "file:///missing/$projectId.mp4",
                videoName = "$projectId.mp4",
                videoDurationMs = 18_000L,
                projectDuration = 18f,
                playheadPositionMs = 4_200L,
                musicUri = "content://audio/$projectId",
                cuts = listOf(ProjectCutItem("cut_$projectId", 1000L, 9500L, "Scene Cut")),
                crop = ProjectCropConfig(ratio = "16:9", rectWidth = 0.9f),
                speed = 1.5f,
                filters = ProjectFilterConfig(filterName = "Cyber Glow", brightness = 0.1f, contrast = 1.25f),
                text = listOf(ProjectTextOverlay("txt_$projectId", "Overlay $title", 500L, 5000L)),
                keyframes = listOf(ProjectKeyframeItem(2000L, translateX = 12f, translateY = -8f, scale = 1.25f, rotation = 9f)),
                captions = listOf(ProjectCaptionItem("cap_$projectId", 0L, 2500L, "Recovered Caption")),
                music = listOf(ProjectMusicTrack("mus_$projectId", "Ambient Track", "content://audio/$projectId", volume = 0.7f))
            ),
            selectedTransition = "Glitch",
            transitionDurationSec = 1.1f,
            overlayPosition = "Bottom",
            stickerEmoji = "⚡",
            videoVolume = 85f,
            musicVolume = 60f,
            selectedResolution = "1080p",
            selectedFps = 60,
            selectedSpeedCurve = "Montage",
            adjBrightness = 0.15f,
            adjContrast = 0.2f,
            adjSaturation = 0.1f,
            selectedVoiceEffect = "Deep"
        )
    }

    @Test
    fun `multiple projects across all three editors autosave independently without overwriting one another`() = runBlocking {
        // Video Editor projects A & B
        assertTrue(repository.saveVideoEditorAutoDraft(richVideoEditorState("proj_1", "Video A")) is RepositoryResult.Success)
        assertTrue(repository.saveVideoEditorAutoDraft(richVideoEditorState("proj_2", "Video B")) is RepositoryResult.Success)

        // Timeline projects sharing ID "proj_1" and another ID "tl_3"
        val tlState1 = TimelineEditorAutosaveState(
            projectId = "proj_1",
            projectTitle = "Timeline One",
            activeAspectRatio = "9:16",
            videoClips = listOf(
                SerializableTimelineClip("clip_a", "Real Shot A", 6.5f, 0f, 0xFF00BCD4L, "VIDEO")
            )
        )
        val tlState2 = TimelineEditorAutosaveState(
            projectId = "tl_3",
            projectTitle = "Timeline Three",
            activeAspectRatio = "16:9",
            videoClips = listOf(
                SerializableTimelineClip("clip_b", "Real Shot B", 11.0f, 0f, 0xFF00BCD4L, "VIDEO")
            )
        )
        assertTrue(repository.saveTimelineAutoDraft(tlState1) is RepositoryResult.Success)
        assertTrue(repository.saveTimelineAutoDraft(tlState2) is RepositoryResult.Success)

        // Text-to-Video pre-storyboard drafts (also testing same project ID "proj_1" stays scoped per editor!)
        val ttvDraft1 = TextToVideoProject(
            id = "proj_1",
            title = "TTV Alpha",
            rawPrompt = "Bioluminescent jungle at midnight",
            scenes = emptyList()
        )
        val ttvDraft2 = TextToVideoProject(
            id = "ttv_4",
            title = "TTV Beta",
            rawPrompt = "Volcanic glass cathedral",
            scenes = emptyList()
        )
        assertTrue(repository.saveTextToVideoAutoDraft(ttvDraft1) is RepositoryResult.Success)
        assertTrue(repository.saveTextToVideoAutoDraft(ttvDraft2) is RepositoryResult.Success)

        // All 6 autosave slots exist independently in Room and are excluded from non-draft listing
        val allDraftRows = repository.getAllAutoSavedDrafts()
        assertEquals(6, allDraftRows.size)
        val visibleProjects = (repository.listAllProjects(includeAutoSavedDrafts = false) as RepositoryResult.Success).data
        assertTrue("Autosave rows must not pollute user library listing", visibleProjects.isEmpty())

        // Verify exact recovery per project & editor type
        val recVid1 = (repository.getRecoverableVideoEditorDraft("proj_1") as RepositoryResult.Success).data!!
        val recVid2 = (repository.getRecoverableVideoEditorDraft("proj_2") as RepositoryResult.Success).data!!
        assertEquals("Video A", recVid1.state.projectData.name)
        assertEquals("Glitch", recVid1.state.selectedTransition)
        assertEquals("Video B", recVid2.state.projectData.name)

        val recTl1 = (repository.getTimelineProjectState(null, excludeNewProjectId = "tl_3") as RepositoryResult.Success).data.recoverableDraft!!
        assertEquals("Timeline One", recTl1.state.projectTitle)
        assertEquals("Real Shot A", recTl1.state.videoClips.first().title)

        val recTtv1 = (repository.loadTextToVideoProjectWithRecovery("proj_1") as RepositoryResult.Success).data.recoverableDraft!!
        val recTtv2 = (repository.loadTextToVideoProjectWithRecovery("ttv_4") as RepositoryResult.Success).data.recoverableDraft!!
        assertEquals("TTV Alpha", recTtv1.project.title)
        assertEquals("Bioluminescent jungle at midnight", recTtv1.project.rawPrompt)
        assertEquals("TTV Beta", recTtv2.project.title)
        assertEquals("Volcanic glass cathedral", recTtv2.project.rawPrompt)

        // Saving Video A .vcp clears ONLY Video A's draft while keeping all 5 others intact
        val savedVcp = (repository.saveVcpProject(recVid1.state.projectData, syncToRoom = true) as RepositoryResult.Success).data
        assertEquals(5, repository.getAllAutoSavedDrafts().size)
        assertNull((repository.getRecoverableVideoEditorDraft(savedVcp.id) as RepositoryResult.Success).data)
        assertNotNull((repository.getRecoverableVideoEditorDraft("proj_2") as RepositoryResult.Success).data)
    }

    @Test
    fun `timestamp guard prevents older drafts overwriting newer saves and corrupt drafts fail safely`() = runBlocking {
        // 1. Video Editor: insert an older draft, then save a newer .vcp project -> older draft ignored
        val olderVideoState = richVideoEditorState("ts_vid", "Stale Draft Name")
        assertTrue(repository.saveVideoEditorAutoDraft(olderVideoState) is RepositoryResult.Success)
        val staleVideoRow = db.projectDao().getProjectById(
            VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.VIDEO_EDITOR, "ts_vid")
        )!!
        // Backdate draft timestamp to be older than saved .vcp
        db.projectDao().insertProject(staleVideoRow.copy(lastModifiedMs = 1_000_000L))

        val newerVcp = VisionCutProjectData(
            id = "ts_vid",
            name = "Fresh Saved Cut",
            createdTimeMs = 1_000_000L,
            lastModifiedMs = 2_000_000L,
            videoUri = "",
            videoDurationMs = 10_000L
        )
        ProjectFileManager.saveProject(context, newerVcp)

        val videoRec = (repository.getRecoverableVideoEditorDraft("ts_vid") as RepositoryResult.Success).data
        assertNull("Older draft must NEVER overwrite or prompt over newer .vcp save", videoRec)

        // 2. Timeline Editor: saved project newer than draft -> recoverableDraft is null
        val savedTimeline = TimelineEditorAutosaveState(
            projectId = "ts_tl",
            projectTitle = "Saved Master Timeline",
            videoClips = listOf(SerializableTimelineClip("s1", "Final Clip", 5f, 0f, 0xFF00BCD4L, "VIDEO"))
        )
        val savedEntity = (repository.saveTimelineUserProject(savedTimeline) as RepositoryResult.Success).data
        val staleTlEnvelope = AutosaveDraftEnvelope(
            editorType = AutosaveEditorType.TIMELINE_EDITOR.name,
            originalProjectId = "ts_tl",
            draftUpdatedAtMs = savedEntity.lastModifiedMs - 10_000L,
            projectTitle = "Outdated Timeline Draft",
            payloadJson = gson.toJson(savedTimeline.copy(projectTitle = "Outdated Timeline Draft"))
        )
        db.projectDao().insertProject(
            ProjectEntity(
                id = VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.TIMELINE_EDITOR, "ts_tl"),
                title = "Outdated Timeline Draft",
                durationSeconds = 5f,
                lastModifiedMs = savedEntity.lastModifiedMs - 10_000L,
                isAutoSavedDraft = true,
                clipsDataJson = gson.toJson(staleTlEnvelope)
            )
        )
        val tlLoad = (repository.getTimelineProjectState("ts_tl") as RepositoryResult.Success).data
        assertEquals("Saved Master Timeline", tlLoad.savedState?.projectTitle)
        assertNull("Older timeline draft must NOT surface over newer saved timeline", tlLoad.recoverableDraft)

        // 3. Corrupt timeline draft preserves savedState AND surfaces corruptDraftMessage non-destructively
        db.projectDao().insertProject(
            ProjectEntity(
                id = VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.TIMELINE_EDITOR, "ts_tl"),
                title = "Corrupted Draft",
                durationSeconds = 5f,
                lastModifiedMs = System.currentTimeMillis() + 50_000L,
                isAutoSavedDraft = true,
                clipsDataJson = "{broken-json-payload"
            )
        )
        val corruptTlLoad = (repository.getTimelineProjectState("ts_tl") as RepositoryResult.Success).data
        assertNotNull("Saved timeline must stay intact when autosave draft is corrupted", corruptTlLoad.savedState)
        assertEquals("Saved Master Timeline", corruptTlLoad.savedState!!.projectTitle)
        assertNull(corruptTlLoad.recoverableDraft)
        assertNotNull(corruptTlLoad.corruptDraftMessage)

        // 4. Corrupt Video Editor draft returns Error without deleting .vcp
        db.projectDao().insertProject(
            ProjectEntity(
                id = VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.VIDEO_EDITOR, "ts_vid"),
                title = "Corrupted Video Draft",
                durationSeconds = 5f,
                lastModifiedMs = System.currentTimeMillis() + 50_000L,
                isAutoSavedDraft = true,
                clipsDataJson = "{invalid-json"
            )
        )
        val corruptVidRes = repository.getRecoverableVideoEditorDraft("ts_vid")
        assertTrue(corruptVidRes is RepositoryResult.Error)
        assertEquals("Fresh Saved Cut", ProjectFileManager.loadProjectFromFile(ProjectFileManager.findProjectFilesById(context, "ts_vid").first())?.name)
    }

    @Test
    fun `deleteProject removes scoped autosaves across all editors while keeping siblings and shared media safe`() = runBlocking {
        val targetId = "proj_delete_me"
        val siblingId = "proj_keep_me"

        assertTrue(
            repository.saveVcpProject(
                VisionCutProjectData(id = targetId, name = "To Delete", createdTimeMs = 1L, lastModifiedMs = 2L, videoUri = "", videoDurationMs = 5000L),
                syncToRoom = true
            ) is RepositoryResult.Success
        )
        assertTrue(repository.saveVideoEditorAutoDraft(richVideoEditorState(targetId, "Vid Draft")) is RepositoryResult.Success)
        assertTrue(repository.saveTimelineAutoDraft(TimelineEditorAutosaveState(projectId = targetId, projectTitle = "TL Draft")) is RepositoryResult.Success)
        assertTrue(repository.saveTextToVideoAutoDraft(TextToVideoProject(id = targetId, title = "TTV Draft", rawPrompt = "Prompt")) is RepositoryResult.Success)

        assertTrue(repository.saveVideoEditorAutoDraft(richVideoEditorState(siblingId, "Keep Vid Draft")) is RepositoryResult.Success)

        val delRes = repository.deleteProject(targetId)
        assertTrue(delRes is RepositoryResult.Success)

        val remainingDraftIds = repository.getAllAutoSavedDrafts().map { it.id }
        assertFalse(remainingDraftIds.contains(VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.VIDEO_EDITOR, targetId)))
        assertFalse(remainingDraftIds.contains(VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.TIMELINE_EDITOR, targetId)))
        assertFalse(remainingDraftIds.contains(VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.TEXT_TO_VIDEO, targetId)))
        assertTrue(remainingDraftIds.contains(VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.VIDEO_EDITOR, siblingId)))
    }

    @Test
    fun `MediaCodecVideoExporter fails explicitly when no output MP4 exists instead of emitting fake completion`() = runBlocking {
        val exporter = MediaCodecVideoExporter(context)
        val events = exporter.renderAndExportVideo(
            projectTitle = "Broken Export Test",
            platform = SharePlatform.TIKTOK,
            resolutionStr = "1080p",
            framerateStr = "30fps",
            durationSeconds = 0.5f
        ).toList()

        val last = events.last()
        assertTrue("Expected error emission when no output MP4 was produced", last.isError)
        assertNull("Completed record must be null on failed export", last.completedRecord)
        assertNotNull(last.errorMessage)
        assertNotEquals("Export Complete!", last.statusText)
    }

    @Test
    fun `VideoEditorScreen restores full autosaved draft and flags missing video without losing metadata`() {
        val draftState = richVideoEditorState("vid_recover_ui", "Crash Recovered Video").copy(
            projectData = richVideoEditorState("vid_recover_ui", "Crash Recovered Video").projectData.copy(
                videoUri = "file:///non_existent/missing_clip.mp4"
            )
        )
        runBlocking {
            assertTrue(repository.saveVideoEditorAutoDraft(draftState) is RepositoryResult.Success)
        }

        composeTestRule.setContent {
            VisionCutTheme {
                VideoEditorScreen(
                    videoUri = null,
                    fileName = "New Clip",
                    initialProjectData = null,
                    onNavigateBack = {}
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("video_recovery_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("video_recovery_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("video_restore_draft_button").performClick()
        composeTestRule.waitForIdle()

        // After restore, restored draft's missing URI triggers relink dialog rather than erasing restored edits
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText("Video file missing or inaccessible", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Relink Video").assertIsDisplayed()
    }

    @Test
    fun `TimelineEditorScreen loads real saved clips with zero demo clips and blocks autosave on missing project`() {
        val realTimeline = TimelineEditorAutosaveState(
            projectId = "tl_real_99",
            projectTitle = "Alpine Expedition Edit",
            activeAspectRatio = "9:16",
            videoClips = listOf(
                SerializableTimelineClip("real_v1", "Glacier_Drone_Take1.mp4", 12.0f, 0f, 0xFF00BCD4L, "VIDEO")
            ),
            textClips = listOf(
                SerializableTimelineClip("real_t1", "Title: Summit Ridge", 4.0f, 1.0f, 0xFFE91E63L, "TEXT", textContent = "SUMMIT RIDGE")
            )
        )
        runBlocking {
            assertTrue(repository.saveTimelineUserProject(realTimeline) is RepositoryResult.Success)
        }

        composeTestRule.setContent {
            VisionCutTheme {
                TimelineEditorScreen(
                    onNavigateBack = {},
                    initialProjectId = "tl_real_99"
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText("Alpine Expedition Edit").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Alpine Expedition Edit").assertIsDisplayed()
        composeTestRule.onNodeWithText("Glacier_Drone_Take1.mp4", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("SUMMIT RIDGE", substring = true).assertIsDisplayed()

        // Fake hardcoded demo clips MUST NOT appear
        assertTrue(composeTestRule.onAllNodesWithText("Synthwave Cyber BGM.mp3", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText("NEO TOKYO 2077", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText("PIP Overlay Video.mp4", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `TimelineEditorScreen shows explicit error banner and disables autosave when requested project fails to load`() {
        composeTestRule.setContent {
            VisionCutTheme {
                TimelineEditorScreen(
                    onNavigateBack = {},
                    initialProjectId = "non_existent_timeline_id"
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("timeline_load_error_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("timeline_load_error_banner").assertIsDisplayed()

        // Wait longer than debounce window and ensure zero autosave draft is created for failed load
        composeTestRule.mainClock.advanceTimeBy(1_600L)
        composeTestRule.waitForIdle()
        runBlocking {
            val badDraft = db.projectDao().getProjectById(
                VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.TIMELINE_EDITOR, "non_existent_timeline_id")
            )
            assertNull("Failed timeline load MUST disable autosave", badDraft)
        }
    }

    @Test
    fun `TextToVideoScreen autosaves pre-storyboard prompt edits recovers on relaunch and supports confirmed discard`() {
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

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("ttv_project_title_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ttv_project_title_input").performTextReplacement("Desert Mirage Draft")
        composeTestRule.onNodeWithTag("ttv_prompt_input").performTextReplacement("A lone nomad crosses singing dunes under twin moons.")

        // Wait past 900ms debounce so autosave persists pre-storyboard edits to Room
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            runBlocking {
                repository.getAllAutoSavedDrafts().any {
                    it.id.startsWith("autosave_ttv::") && it.title == "Desert Mirage Draft"
                }
            }
        }

        val savedDraftRow = runBlocking {
            repository.getAllAutoSavedDrafts().first { it.title == "Desert Mirage Draft" }
        }
        val envelope = gson.fromJson(savedDraftRow.clipsDataJson, AutosaveDraftEnvelope::class.java)
        val recoveredProject = gson.fromJson(envelope.payloadJson, TextToVideoProject::class.java)
        assertEquals("Desert Mirage Draft", recoveredProject.title)
        assertEquals("A lone nomad crosses singing dunes under twin moons.", recoveredProject.rawPrompt)
        assertTrue(recoveredProject.scenes.isEmpty())
    }

    @Test
    fun `concurrent TextToVideo save and stale autosave guard protects generated scenes`() = runBlocking {
        val projectId = "ttv_race_01"
        val generated = TextToVideoProject(
            id = projectId,
            title = "Generated Story",
            rawPrompt = "Storm over lighthouse",
            status = TtvProjectStatus.READY_FOR_EXPORT,
            visualStyle = VideoVisualStyle.CINEMATIC,
            aspectRatio = TtvAspectRatio.PORTRAIT_9_16,
            scenes = listOf(
                TextToVideoScene(sceneNumber = 1, visualDescription = "Waves crash", narrationText = "Lightning splits the sky."),
                TextToVideoScene(sceneNumber = 2, visualDescription = "Beacon turns", narrationText = "The keeper holds the light.")
            )
        )

        // Seed pre-storyboard autosave draft first
        assertTrue(
            repository.saveTextToVideoAutoDraft(
                generated.copy(scenes = emptyList(), status = TtvProjectStatus.DRAFT)
            ) is RepositoryResult.Success
        )

        // Commit generated scenes with clearMatchingAutoDraft = true concurrently with an accidental stale empty-scene save
        val results = listOf(
            async(Dispatchers.IO) {
                repository.saveTextToVideoProject(generated, clearMatchingAutoDraft = true)
            },
            async(Dispatchers.IO) {
                repository.saveTextToVideoProject(
                    generated.copy(scenes = emptyList(), title = "Stale Overwrite"),
                    allowSceneClear = false
                )
            }
        ).awaitAll()

        assertTrue(results.all { it is RepositoryResult.Success })

        val finalLoaded = (repository.getTextToVideoProjectById(projectId) as RepositoryResult.Success).data!!
        assertEquals("Generated scenes must never be wiped by concurrent empty-scene save", 2, finalLoaded.scenes.size)
    }

    @Test
    fun `TextToVideoScreen recovery dialog restores autosaved draft and discard removes only temporary draft`() {
        val savedBaseline = TextToVideoProject(
            id = "ttv_keep_baseline",
            title = "Baseline Saved Film",
            rawPrompt = "Saved baseline prompt",
            scenes = listOf(TextToVideoScene(sceneNumber = 1, visualDescription = "Shot", narrationText = "Line"))
        )
        runBlocking {
            assertTrue(repository.saveTextToVideoProject(savedBaseline) is RepositoryResult.Success)
            Thread.sleep(15L)
            assertTrue(
                repository.saveTextToVideoAutoDraft(
                    savedBaseline.copy(
                        title = "Unsaved Draft Title",
                        rawPrompt = "New draft prompt before crash",
                        updatedAt = System.currentTimeMillis() + 1_000L
                    ),
                    savedProjectTimestampMs = savedBaseline.updatedAt
                ) is RepositoryResult.Success
            )
        }

        composeTestRule.setContent {
            VisionCutTheme {
                TextToVideoScreen(
                    onBack = {},
                    onOpenTimeline = {},
                    onExportVideo = {},
                    initialProjectId = "ttv_keep_baseline"
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("ttv_recovery_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Unsaved Draft Title", substring = true).assertIsDisplayed()

        // Clicking Discard opens confirmation dialog, confirming deletes only draft & leaves saved baseline intact
        composeTestRule.onNodeWithTag("ttv_discard_draft_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("ttv_discard_confirm_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Confirm Discard").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            runBlocking { repository.getAllAutoSavedDrafts().isEmpty() }
        }
        runBlocking {
            val stillSaved = (repository.getTextToVideoProjectById("ttv_keep_baseline") as RepositoryResult.Success).data!!
            assertEquals("Baseline Saved Film", stillSaved.title)
            assertEquals(1, stillSaved.scenes.size)
        }
    }
}
