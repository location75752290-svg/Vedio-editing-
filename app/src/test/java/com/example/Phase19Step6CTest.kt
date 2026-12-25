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
import com.example.domain.model.BasicAdjustments
import com.example.domain.model.BasicAudioClipModel
import com.example.domain.model.BasicClipModel
import com.example.domain.model.BasicEditorAutosaveState
import com.example.domain.model.BasicFilterPreset
import com.example.domain.model.BasicStickerCategory
import com.example.domain.model.BasicStickerLayer
import com.example.domain.model.BasicTextAlignment
import com.example.domain.model.BasicTextLayer
import com.example.domain.model.BasicTimelineProject
import com.example.domain.model.BasicTransitionType
import com.example.domain.model.CropAspectRatioPreset
import com.example.domain.model.CropNormalizedRect
import com.example.domain.model.ProEffectInstance
import com.example.domain.model.ProEffectType
import com.example.domain.model.SerializableTimelineClip
import com.example.domain.model.TextToVideoProject
import com.example.domain.model.TimelineEditorAutosaveState
import com.example.domain.model.VideoEditorAutosaveState
import com.example.domain.model.VisionCutProjectData
import com.example.domain.repository.RepositoryResult
import com.example.domain.repository.VisionCutRepository
import com.example.engine.MediaUriManager
import com.example.engine.ProjectFileManager
import com.example.ui.screens.BasicEditScreen
import com.example.ui.theme.VisionCutTheme
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class Phase19Step6CTest {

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

    private fun createTempVideoFile(name: String): File {
        val mediaDir = File(context.filesDir, MediaUriManager.APP_MEDIA_DIR_NAME)
        mediaDir.mkdirs()
        return File(mediaDir, name).apply {
            writeBytes(byteArrayOf(0x00, 0x00, 0x00, 0x18, 0x66, 0x74, 0x79, 0x70))
        }
    }

    private fun richBasicEditorState(
        projectId: String,
        title: String,
        mediaUri: String = "file:///missing/$projectId.mp4"
    ): BasicEditorAutosaveState {
        val clip1 = BasicClipModel(
            id = "clip_1_$projectId",
            mediaUri = mediaUri,
            title = "Scene 1",
            sourceDurationMs = 15_000L,
            trimStartMs = 1_200L,
            trimEndMs = 9_400L,
            timelineStartMs = 0L,
            speed = 1.5f,
            keepPitch = false,
            volume = 0.75f,
            isMuted = false,
            fadeInDurationMs = 300L,
            fadeOutDurationMs = 450L,
            rotationDegrees = 90,
            flipHorizontal = true,
            flipVertical = false,
            cropPreset = CropAspectRatioPreset.RATIO_9_16,
            cropRect = CropNormalizedRect(left = 0.1f, top = 0.05f, right = 0.9f, bottom = 0.95f),
            filterPreset = BasicFilterPreset.VINTAGE,
            filterIntensity = 0.82f,
            adjustments = BasicAdjustments(
                brightness = 12f,
                contrast = 20f,
                saturation = -8f,
                temperature = 14f,
                tint = -5f,
                highlights = 10f,
                shadows = -12f,
                sharpen = 18f
            ),
            transitionIn = BasicTransitionType.DISSOLVE,
            transitionInDurationMs = 700L,
            effects = listOf(
                ProEffectInstance(
                    id = "fx_1",
                    type = ProEffectType.KALEIDOSCOPE,
                    isEnabled = true,
                    intensity = 0.65f,
                    speed = 1.2f,
                    blendMode = "Screen"
                )
            )
        )
        val clip2 = BasicClipModel(
            id = "clip_2_$projectId",
            mediaUri = mediaUri,
            title = "Scene 2 (Split)",
            sourceDurationMs = 15_000L,
            trimStartMs = 9_400L,
            trimEndMs = 14_000L,
            timelineStartMs = clip1.trimmedDurationMs,
            speed = 1.0f,
            isMuted = true,
            filterPreset = BasicFilterPreset.BLACK_AND_WHITE
        )
        val project = BasicTimelineProject(
            id = projectId,
            name = title,
            videoClips = listOf(clip1, clip2),
            audioClips = listOf(
                BasicAudioClipModel(
                    id = "aud_1",
                    title = "Background Score",
                    uri = "content://audio/$projectId",
                    timelineStartMs = 500L,
                    durationMs = 6_000L,
                    volume = 0.6f,
                    isMuted = false,
                    fadeInDurationMs = 400L,
                    fadeOutDurationMs = 600L
                )
            ),
            textLayers = listOf(
                BasicTextLayer(
                    id = "txt_1",
                    text = "Title for $title",
                    startTimeMs = 200L,
                    endTimeMs = 3_800L,
                    positionX = 0.45f,
                    positionY = 0.25f,
                    scale = 1.3f,
                    rotation = -5f,
                    fontFamily = "Bold",
                    fontSizeSp = 28f,
                    alignment = BasicTextAlignment.LEFT,
                    textColorHex = "#FFE082",
                    bgColorHex = "#80000000",
                    hasBackground = true,
                    bgRadiusDp = 12f,
                    opacity = 0.92f
                )
            ),
            stickerLayers = listOf(
                BasicStickerLayer(
                    id = "stk_1",
                    category = BasicStickerCategory.EMOJI,
                    content = "⚡",
                    startTimeMs = 1_000L,
                    endTimeMs = 4_200L,
                    positionX = 0.72f,
                    positionY = 0.4f,
                    scale = 1.4f,
                    rotation = 15f,
                    opacity = 0.85f,
                    tintColorHex = "#00E5FF"
                )
            ),
            currentPlayheadMs = 2_450L,
            lastModifiedMs = 1_700_000_005_000L
        )
        return BasicEditorAutosaveState(
            project = project,
            selectedClipId = clip2.id,
            selectedTextId = "txt_1",
            selectedStickerId = "stk_1",
            timelineZoom = 1.75f
        )
    }

    @Test
    fun `full basic editor edit state serializes and restores every parameter accurately`() = runBlocking {
        val original = richBasicEditorState("basic_full_01", "Director Cut Basic")
        assertTrue(repository.saveBasicEditorAutoDraft(original) is RepositoryResult.Success)

        val loadRes = repository.getBasicEditorProjectState("basic_full_01")
        assertTrue(loadRes is RepositoryResult.Success)
        val draft = (loadRes as RepositoryResult.Success).data.recoverableDraft
        assertNotNull(draft)

        val restored = draft!!.state
        assertEquals(original.project.id, restored.project.id)
        assertEquals(original.project.name, restored.project.name)
        assertEquals(2, restored.project.videoClips.size)
        assertEquals(original.selectedClipId, restored.selectedClipId)
        assertEquals(original.selectedTextId, restored.selectedTextId)
        assertEquals(original.selectedStickerId, restored.selectedStickerId)
        assertEquals(original.timelineZoom, restored.timelineZoom, 0.001f)
        assertEquals(original.project.currentPlayheadMs, restored.project.currentPlayheadMs)

        val c1 = restored.project.videoClips[0]
        assertEquals(1_200L, c1.trimStartMs)
        assertEquals(9_400L, c1.trimEndMs)
        assertEquals(1.5f, c1.speed, 0.001f)
        assertFalse(c1.keepPitch)
        assertEquals(0.75f, c1.volume, 0.001f)
        assertEquals(300L, c1.fadeInDurationMs)
        assertEquals(450L, c1.fadeOutDurationMs)
        assertEquals(90, c1.rotationDegrees)
        assertTrue(c1.flipHorizontal)
        assertFalse(c1.flipVertical)
        assertEquals(CropAspectRatioPreset.RATIO_9_16, c1.cropPreset)
        assertEquals(0.1f, c1.cropRect.left, 0.001f)
        assertEquals(BasicFilterPreset.VINTAGE, c1.filterPreset)
        assertEquals(0.82f, c1.filterIntensity, 0.001f)
        assertEquals(12f, c1.adjustments.brightness, 0.001f)
        assertEquals(-12f, c1.adjustments.shadows, 0.001f)
        assertEquals(BasicTransitionType.DISSOLVE, c1.transitionIn)
        assertEquals(700L, c1.transitionInDurationMs)
        assertEquals(1, c1.effects.size)
        assertEquals(ProEffectType.KALEIDOSCOPE, c1.effects[0].type)
        assertEquals("Screen", c1.effects[0].blendMode)

        assertEquals(1, restored.project.audioClips.size)
        assertEquals("Background Score", restored.project.audioClips[0].title)
        assertEquals(1, restored.project.textLayers.size)
        assertEquals("Title for Director Cut Basic", restored.project.textLayers[0].text)
        assertEquals(BasicTextAlignment.LEFT, restored.project.textLayers[0].alignment)
        assertEquals(1, restored.project.stickerLayers.size)
        assertEquals("⚡", restored.project.stickerLayers[0].content)
    }

    @Test
    fun `multiple basic editor and cross-editor drafts sharing ID stay isolated and excluded from library listing`() = runBlocking {
        val sharedId = "shared_proj_42"
        val secondBasicId = "basic_second_99"

        assertTrue(repository.saveBasicEditorAutoDraft(richBasicEditorState(sharedId, "Basic Shared")) is RepositoryResult.Success)
        assertTrue(repository.saveBasicEditorAutoDraft(richBasicEditorState(secondBasicId, "Basic Second")) is RepositoryResult.Success)
        assertTrue(
            repository.saveVideoEditorAutoDraft(
                VideoEditorAutosaveState(
                    projectData = VisionCutProjectData(id = sharedId, name = "Video Shared", createdTimeMs = 1L, lastModifiedMs = 2L, videoUri = "", videoDurationMs = 5000L)
                )
            ) is RepositoryResult.Success
        )
        assertTrue(
            repository.saveTimelineAutoDraft(
                TimelineEditorAutosaveState(
                    projectId = sharedId,
                    projectTitle = "Timeline Shared",
                    videoClips = listOf(SerializableTimelineClip("c1", "Clip", 4f, 0f, 0xFF00BCD4L, "VIDEO"))
                )
            ) is RepositoryResult.Success
        )
        assertTrue(
            repository.saveTextToVideoAutoDraft(
                TextToVideoProject(id = sharedId, title = "TTV Shared", rawPrompt = "A calm fjord")
            ) is RepositoryResult.Success
        )

        assertEquals(5, repository.getAllAutoSavedDrafts().size)
        val visible = (repository.listAllProjects(includeAutoSavedDrafts = false) as RepositoryResult.Success).data
        assertTrue("Autosave drafts must never pollute library listings", visible.isEmpty())

        // Manually saving Basic Shared clears ONLY autosave_basic::shared_proj_42
        val saveRes = repository.saveBasicEditorUserProject(richBasicEditorState(sharedId, "Basic Shared Saved"))
        assertTrue(saveRes is RepositoryResult.Success)
        val remainingIds = repository.getAllAutoSavedDrafts().map { it.id }
        assertFalse(remainingIds.contains(VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.BASIC_EDITOR, sharedId)))
        assertTrue(remainingIds.contains(VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.BASIC_EDITOR, secondBasicId)))
        assertTrue(remainingIds.contains(VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.VIDEO_EDITOR, sharedId)))
        assertTrue(remainingIds.contains(VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.TIMELINE_EDITOR, sharedId)))
        assertTrue(remainingIds.contains(VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.TEXT_TO_VIDEO, sharedId)))

        // Deleting sharedId removes its saved row and all scoped autosaves (including basic if present), leaving sibling intact
        assertTrue(repository.saveBasicEditorAutoDraft(richBasicEditorState(sharedId, "Basic Shared Draft Again")) is RepositoryResult.Success)
        assertTrue(repository.deleteProject(sharedId) is RepositoryResult.Success)

        val afterDeleteIds = repository.getAllAutoSavedDrafts().map { it.id }
        assertFalse(afterDeleteIds.contains(VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.BASIC_EDITOR, sharedId)))
        assertFalse(afterDeleteIds.contains(VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.VIDEO_EDITOR, sharedId)))
        assertFalse(afterDeleteIds.contains(VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.TIMELINE_EDITOR, sharedId)))
        assertFalse(afterDeleteIds.contains(VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.TEXT_TO_VIDEO, sharedId)))
        assertTrue(afterDeleteIds.contains(VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.BASIC_EDITOR, secondBasicId)))
    }

    @Test
    fun `isBasicEditorRoomProject accurately distinguishes Basic Editor Room rows from Timeline Editor rows`() = runBlocking {
        val basicEntity = (repository.saveBasicEditorUserProject(richBasicEditorState("basic_kind_1", "Basic Kind")) as RepositoryResult.Success).data
        val timelineEntity = (repository.saveTimelineUserProject(
            TimelineEditorAutosaveState(
                projectId = "tl_kind_1",
                projectTitle = "Timeline Kind",
                videoClips = listOf(SerializableTimelineClip("tc1", "Shot", 5f, 0f, 0xFF00BCD4L, "VIDEO"))
            )
        ) as RepositoryResult.Success).data

        assertTrue(VisionCutRepository.isBasicEditorRoomProject(basicEntity))
        assertFalse(VisionCutRepository.isBasicEditorRoomProject(timelineEntity))
        assertFalse(VisionCutRepository.isBasicEditorRoomProject(null))
    }

    @Test
    fun `timestamp guard prevents older draft from prompting over newer saved basic project`() = runBlocking {
        val projectId = "basic_ts_guard"
        val saved = (repository.saveBasicEditorUserProject(richBasicEditorState(projectId, "Saved Latest Version")) as RepositoryResult.Success).data

        val olderDraftState = richBasicEditorState(projectId, "Stale Draft Version")
        val staleEnvelope = AutosaveDraftEnvelope(
            editorType = AutosaveEditorType.BASIC_EDITOR.name,
            originalProjectId = projectId,
            draftUpdatedAtMs = saved.lastModifiedMs - 5_000L,
            savedProjectTimestampMs = saved.lastModifiedMs,
            projectTitle = "Stale Draft Version",
            payloadJson = gson.toJson(olderDraftState)
        )
        db.projectDao().insertProject(
            ProjectEntity(
                id = VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.BASIC_EDITOR, projectId),
                title = "Stale Draft Version",
                durationSeconds = 12f,
                lastModifiedMs = saved.lastModifiedMs - 5_000L,
                isAutoSavedDraft = true,
                clipsDataJson = gson.toJson(staleEnvelope)
            )
        )

        val loadRes = (repository.getBasicEditorProjectState(projectId) as RepositoryResult.Success).data
        assertEquals("Saved Latest Version", loadRes.savedState?.project?.name)
        assertNull("Older Basic Editor draft must NOT overwrite or prompt over newer save", loadRes.recoverableDraft)
    }

    @Test
    fun `blank ID autosave fails explicitly and corrupt draft preserves valid saved basic project`() {
        val projectId = "basic_corrupt_draft"
        runBlocking {
            val blankRes = repository.saveBasicEditorAutoDraft(richBasicEditorState("   ", "No ID"))
            assertTrue(blankRes is RepositoryResult.Error)

            val saved = (repository.saveBasicEditorUserProject(richBasicEditorState(projectId, "Safe Saved Project")) as RepositoryResult.Success).data

            // Corrupt the autosave draft row only
            db.projectDao().insertProject(
                ProjectEntity(
                    id = VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.BASIC_EDITOR, projectId),
                    title = "Broken Draft",
                    durationSeconds = 10f,
                    lastModifiedMs = saved.lastModifiedMs + 10_000L,
                    isAutoSavedDraft = true,
                    clipsDataJson = "{not-valid-json"
                )
            )

            val loadRes = (repository.getBasicEditorProjectState(projectId) as RepositoryResult.Success).data
            assertNotNull(loadRes.savedState)
            assertEquals("Safe Saved Project", loadRes.savedState!!.project.name)
            assertNull(loadRes.recoverableDraft)
            assertNotNull(loadRes.corruptDraftMessage)
            assertEquals(
                VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.BASIC_EDITOR, projectId),
                loadRes.corruptDraftRowId
            )
        }

        // UI renders corrupt draft banner while still displaying saved project title
        composeTestRule.setContent {
            VisionCutTheme {
                BasicEditScreen(
                    videoUri = null,
                    videoFileName = "",
                    initialProjectId = projectId,
                    repository = repository,
                    onNavigateBack = {}
                )
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("basic_corrupt_draft_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("basic_corrupt_draft_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Safe Saved Project").assertIsDisplayed()
    }

    @Test
    fun `missing or corrupted saved basic project displays load error banner and disables autosave`() {
        composeTestRule.setContent {
            VisionCutTheme {
                BasicEditScreen(
                    videoUri = null,
                    videoFileName = "",
                    initialProjectId = "basic_does_not_exist",
                    repository = repository,
                    onNavigateBack = {}
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("basic_load_error_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("basic_load_error_banner").assertIsDisplayed()

        // Advance past debounce interval and verify zero draft rows were created
        composeTestRule.mainClock.advanceTimeBy(1_800L)
        composeTestRule.waitForIdle()
        runBlocking {
            val badDraft = db.projectDao().getProjectById(
                VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.BASIC_EDITOR, "basic_does_not_exist")
            )
            assertNull("Failed Basic Editor load MUST disable autosave", badDraft)
        }
    }

    @Test
    fun `BasicEditScreen shows autosave error banner on write failure`() {
        val sampleFile = createTempVideoFile("basic_autosave_fail.mp4")
        val failingRepo = object : VisionCutRepository(context) {
            override suspend fun saveBasicEditorAutoDraft(
                state: BasicEditorAutosaveState,
                savedProjectTimestampMs: Long
            ): RepositoryResult<Unit> = RepositoryResult.Error("Simulated disk full")
        }

        composeTestRule.setContent {
            VisionCutTheme {
                BasicEditScreen(
                    videoUri = Uri.fromFile(sampleFile),
                    videoFileName = "basic_autosave_fail.mp4",
                    initialProjectId = null,
                    repository = failingRepo,
                    onNavigateBack = {}
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("basic_title_edit_trigger").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("basic_title_edit_trigger").performClick()
        composeTestRule.onNodeWithTag("basic_rename_input").performTextReplacement("Disk Full Draft")
        composeTestRule.onNodeWithText("Rename").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("basic_autosave_error_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("basic_autosave_error_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Simulated disk full", substring = true).assertIsDisplayed()
    }

    @Test
    fun `BasicEditScreen debounces edit and persists project-scoped draft to Room`() {
        val sampleFile = createTempVideoFile("basic_autosave_ok.mp4")
        composeTestRule.setContent {
            VisionCutTheme {
                BasicEditScreen(
                    videoUri = Uri.fromFile(sampleFile),
                    videoFileName = "basic_autosave_ok.mp4",
                    initialProjectId = null,
                    repository = repository,
                    onNavigateBack = {}
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("basic_title_edit_trigger").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("basic_title_edit_trigger").performClick()
        composeTestRule.onNodeWithTag("basic_rename_input").performTextReplacement("Debounced Basic Draft")
        composeTestRule.onNodeWithText("Rename").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            runBlocking {
                repository.getAllAutoSavedDrafts().any {
                    it.id.startsWith("autosave_basic::") && it.title == "Debounced Basic Draft"
                }
            }
        }
        runBlocking {
            val visible = (repository.listAllProjects(includeAutoSavedDrafts = false) as RepositoryResult.Success).data
            assertTrue("Autosaved Basic Editor draft must not appear in library list", visible.isEmpty())
        }
    }

    @Test
    fun `BasicEditScreen persists debounced edit to Room and restores missing-media draft cleanly`() {
        val projectId = "basic_recover_ui"
        val draftState = richBasicEditorState(
            projectId = projectId,
            title = "Recovered Coastal Edit",
            mediaUri = "file:///non_existent/coastal_missing.mp4"
        )
        runBlocking {
            assertTrue(repository.saveBasicEditorAutoDraft(draftState) is RepositoryResult.Success)
        }

        composeTestRule.setContent {
            VisionCutTheme {
                BasicEditScreen(
                    videoUri = null,
                    videoFileName = "",
                    initialProjectId = projectId,
                    repository = repository,
                    onNavigateBack = {}
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("basic_recovery_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("basic_recovery_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("basic_restore_draft_button").performClick()
        composeTestRule.waitForIdle()

        // Missing media dialog & banner must surface while preserving recovered title/edits
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("basic_missing_media_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("basic_missing_media_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Keep Edits").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("basic_missing_media_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Recovered Coastal Edit").assertIsDisplayed()

        // Export attempt with missing media must fail honestly (no SampleVideoProvider fallback)
        composeTestRule.onNodeWithTag("basic_save_to_gallery_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("dialog_dismiss_save_error").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Relink the video before exporting", substring = true).assertIsDisplayed()
    }

    @Test
    fun `BasicEditScreen discard confirmation deletes only draft and keeps saved baseline intact`() {
        val projectId = "basic_discard_ui"
        val baseline = richBasicEditorState(projectId, "Saved Baseline Basic")
        runBlocking {
            val saved = (repository.saveBasicEditorUserProject(baseline) as RepositoryResult.Success).data
            Thread.sleep(15L)
            assertTrue(
                repository.saveBasicEditorAutoDraft(
                    baseline.copy(project = baseline.project.copy(name = "Unsaved Rename Draft")),
                    savedProjectTimestampMs = saved.lastModifiedMs
                ) is RepositoryResult.Success
            )
        }

        composeTestRule.setContent {
            VisionCutTheme {
                BasicEditScreen(
                    videoUri = null,
                    videoFileName = "",
                    initialProjectId = projectId,
                    repository = repository,
                    onNavigateBack = {}
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("basic_recovery_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("basic_discard_draft_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("basic_discard_confirm_dialog").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Confirm Discard").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            runBlocking { repository.getAllAutoSavedDrafts().isEmpty() }
        }
        runBlocking {
            val stillSaved = (repository.getBasicEditorProjectState(projectId) as RepositoryResult.Success).data.savedState
            assertEquals("Saved Baseline Basic", stillSaved?.project?.name)
        }
        composeTestRule.onNodeWithText("Saved Baseline Basic").assertIsDisplayed()
    }

    @Test
    fun `BasicEditScreen export fails honestly when active edits exist on an accessible file`() {
        val realFile = createTempVideoFile("edited_source.mp4")
        val editedState = richBasicEditorState(
            projectId = "basic_export_truth",
            title = "Edited Clip Export Gate",
            mediaUri = Uri.fromFile(realFile).toString()
        )
        runBlocking {
            assertTrue(repository.saveBasicEditorUserProject(editedState) is RepositoryResult.Success)
        }

        composeTestRule.setContent {
            VisionCutTheme {
                BasicEditScreen(
                    videoUri = null,
                    videoFileName = "",
                    initialProjectId = "basic_export_truth",
                    repository = repository,
                    onNavigateBack = {}
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText("Edited Clip Export Gate").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("basic_save_to_gallery_button").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("dialog_dismiss_save_error").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("does not yet encode", substring = true).assertIsDisplayed()
    }
}
