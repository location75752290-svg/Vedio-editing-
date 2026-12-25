package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.domain.model.TextToVideoProject
import com.example.domain.model.TextToVideoScene
import com.example.domain.model.TtvAspectRatio
import com.example.domain.model.TtvProjectStatus
import com.example.domain.model.VideoPromptCategory
import com.example.domain.model.VideoVisualStyle
import com.example.domain.model.VisionCutProjectData
import com.example.domain.repository.ProjectSourceType
import com.example.domain.repository.RepositoryResult
import com.example.domain.repository.UnifiedProjectRecord
import com.example.domain.repository.VisionCutRepository
import com.example.engine.ProjectFileManager
import com.example.ui.components.NavTab
import com.example.ui.navigation.AppNavigation
import com.example.ui.navigation.AppScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.theme.VisionCutTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
class Phase19Step5Test {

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
    fun `projects screen shows genuine empty state without seeding demo projects`() {
        composeTestRule.setContent {
            VisionCutTheme {
                ProjectsScreen(repository = repository)
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("projects_empty_state").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("projects_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithText("No Saved Projects Yet").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("Cyberpunk Neo City Vlog").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText("14.2 GB / 50 GB Used").fetchSemanticsNodes().isEmpty())

        runBlocking {
            val savedOnDisk = ProjectFileManager.listSavedProjects(context)
            assertTrue("Empty ProjectsScreen must not seed demo .vcp files", savedOnDisk.isEmpty())
        }
    }

    @Test
    fun `projects screen renders real vcp ttv and room projects with missing media indicator and real open payload`() {
        val validVideoFile = File(context.cacheDir, "step5_valid_clip.mp4").apply {
            writeText("mp4-bytes")
        }
        val missingVideoPath = File(context.cacheDir, "step5_does_not_exist.mp4").absolutePath

        runBlocking {
            repository.saveVcpProject(
                VisionCutProjectData(
                    id = "vcp_real_1",
                    name = "Mountain Timelapse",
                    createdTimeMs = 1_700_000_001_000L,
                    lastModifiedMs = 1_700_000_010_000L,
                    videoUri = Uri.fromFile(validVideoFile).toString(),
                    videoDurationMs = 12_000L,
                    filePath = ""
                ),
                syncToRoom = true
            )
            repository.saveVcpProject(
                VisionCutProjectData(
                    id = "vcp_missing_2",
                    name = "Broken Link Edit",
                    createdTimeMs = 1_700_000_002_000L,
                    lastModifiedMs = 1_700_000_009_000L,
                    videoUri = "file://$missingVideoPath",
                    videoDurationMs = 8_000L,
                    filePath = ""
                ),
                syncToRoom = false
            )
            repository.saveTextToVideoProject(
                TextToVideoProject(
                    id = "ttv_real_3",
                    title = "Neon Rain Storyboard",
                    rawPrompt = "Futuristic courier rides through rain",
                    promptCategory = VideoPromptCategory.CINEMATIC,
                    visualStyle = VideoVisualStyle.CINEMATIC,
                    aspectRatio = TtvAspectRatio.PORTRAIT_9_16,
                    status = TtvProjectStatus.DRAFT,
                    scenes = listOf(
                        TextToVideoScene(
                            sceneNumber = 1,
                            durationSeconds = 4f,
                            visualDescription = "Rain-slicked neon street",
                            narrationText = "Through midnight rain."
                        )
                    )
                )
            )
            repository.saveUserProject(
                id = "room_real_4",
                title = "Podcast Timeline Draft",
                durationSec = 45f,
                clipsJson = ""
            )
        }

        var openedRecord: UnifiedProjectRecord? = null
        composeTestRule.setContent {
            VisionCutTheme {
                ProjectsScreen(
                    repository = repository,
                    onOpenUnifiedProject = { openedRecord = it }
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("projects_list").fetchSemanticsNodes().isNotEmpty() &&
                composeTestRule.onAllNodesWithText("Neon Rain Storyboard").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithText("Neon Rain Storyboard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("projects_list").performScrollToNode(hasTestTag("project_card_room_real_4"))
        composeTestRule.onNodeWithText("Podcast Timeline Draft").assertIsDisplayed()
        composeTestRule.onNodeWithTag("projects_list").performScrollToNode(hasTestTag("project_card_vcp_real_1"))
        composeTestRule.onNodeWithText("Mountain Timelapse").assertIsDisplayed()
        composeTestRule.onNodeWithTag("projects_list").performScrollToNode(hasTestTag("project_card_vcp_missing_2"))
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText("Missing Media").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Broken Link Edit").assertIsDisplayed()
        composeTestRule.onNodeWithText("Missing Media").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("Travel Memories Montage").fetchSemanticsNodes().isEmpty())

        composeTestRule.onNodeWithTag("projects_list").performScrollToNode(hasTestTag("project_card_ttv_real_3"))
        composeTestRule.onNodeWithTag("project_card_ttv_real_3").performClick()
        assertNotNull(openedRecord)
        assertEquals("ttv_real_3", openedRecord?.id)
        assertEquals(ProjectSourceType.TEXT_TO_VIDEO, openedRecord?.primarySource)
    }

    @Test
    fun `projects screen rename duplicate share error and delete confirmation mutate repository safely`() {
        val validVideoFile = File(context.cacheDir, "step5_action_clip.mp4").apply {
            writeText("mp4-bytes")
        }
        runBlocking {
            repository.saveVcpProject(
                VisionCutProjectData(
                    id = "vcp_action_1",
                    name = "Original Vlog",
                    createdTimeMs = 1_700_000_001_000L,
                    lastModifiedMs = 1_700_000_010_000L,
                    videoUri = Uri.fromFile(validVideoFile).toString(),
                    videoDurationMs = 15_000L,
                    filePath = ""
                ),
                syncToRoom = true
            )
            repository.saveUserProject(
                id = "room_only_1",
                title = "Room Only Draft",
                durationSec = 20f,
                clipsJson = ""
            )
        }

        composeTestRule.setContent {
            VisionCutTheme {
                ProjectsScreen(repository = repository)
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("projects_list").fetchSemanticsNodes().isNotEmpty() &&
                composeTestRule.onAllNodesWithText("Room Only Draft").fetchSemanticsNodes().isNotEmpty()
        }

        // 1. Rename Project
        composeTestRule.onNodeWithTag("projects_list").performScrollToNode(hasTestTag("project_card_vcp_action_1"))
        composeTestRule.onNodeWithTag("project_options_vcp_action_1").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("project_menu_rename_vcp_action_1").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("project_menu_rename_vcp_action_1").performClick()
        composeTestRule.onNodeWithTag("rename_project_input").performTextReplacement("Renamed Vlog")
        composeTestRule.onNodeWithTag("rename_project_confirm").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText("Renamed Vlog").fetchSemanticsNodes().isNotEmpty()
        }
        runBlocking {
            val loaded = (repository.getProjectById("vcp_action_1") as RepositoryResult.Success).data
            assertEquals("Renamed Vlog", loaded?.title)
        }

        // 2. Duplicate Project
        composeTestRule.onNodeWithTag("projects_list").performScrollToNode(hasTestTag("project_card_vcp_action_1"))
        composeTestRule.onNodeWithTag("project_options_vcp_action_1").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("project_menu_duplicate_vcp_action_1").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("project_menu_duplicate_vcp_action_1").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText("Renamed Vlog Copy").fetchSemanticsNodes().isNotEmpty()
        }

        // 3. Share on Room-only project must surface explicit error (never fake success)
        composeTestRule.onNodeWithTag("projects_list").performScrollToNode(hasTestTag("project_card_room_only_1"))
        composeTestRule.onNodeWithTag("project_options_room_only_1").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("project_menu_share_room_only_1").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("project_menu_share_room_only_1").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("projects_feedback_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("projects_feedback_banner").assertIsDisplayed()

        // 4. Delete confirmation: Cancel keeps project, Confirm deletes it
        composeTestRule.onNodeWithTag("projects_list").performScrollToNode(hasTestTag("project_card_room_only_1"))
        composeTestRule.onNodeWithTag("project_options_room_only_1").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("project_menu_delete_room_only_1").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("project_menu_delete_room_only_1").performClick()
        composeTestRule.onNodeWithTag("delete_project_cancel").performClick()
        composeTestRule.onNodeWithText("Room Only Draft").assertIsDisplayed()

        composeTestRule.onNodeWithTag("project_options_room_only_1").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("project_menu_delete_room_only_1").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("project_menu_delete_room_only_1").performClick()
        composeTestRule.onNodeWithTag("delete_project_confirm").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText("Room Only Draft").fetchSemanticsNodes().isEmpty()
        }
        runBlocking {
            val deleted = (repository.getProjectById("room_only_1") as RepositoryResult.Success).data
            assertNull(deleted)
        }
    }

    @Test
    fun `home screen recent projects show real ordered items or empty state without fake demo cards`() {
        composeTestRule.setContent {
            VisionCutTheme {
                HomeScreen(
                    onNewProjectClick = {},
                    onNavigateToTemplates = {},
                    onNavigateToAiTools = {},
                    onNavigateToProjects = {},
                    repository = repository
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("home_recent_empty_state").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_recent_empty_state").performScrollTo().assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("AI Voiceover Promo Video").fetchSemanticsNodes().isEmpty())

        runBlocking {
            repository.saveVcpProject(
                VisionCutProjectData(
                    id = "home_older",
                    name = "Older Studio Edit",
                    createdTimeMs = 1_700_000_001_000L,
                    lastModifiedMs = 1_700_000_001_000L,
                    videoUri = "",
                    videoDurationMs = 5_000L,
                    filePath = ""
                ),
                syncToRoom = false
            )
            repository.saveTextToVideoProject(
                TextToVideoProject(
                    id = "home_newest_ttv",
                    title = "Newest AI Director Story",
                    rawPrompt = "Orbital sunrise"
                )
            )
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("home_recent_project_home_newest_ttv").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_recent_project_home_newest_ttv").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Newest AI Director Story").assertIsDisplayed()
    }

    @Test
    fun `navigation opens saved ttv project with initialProjectId and shows error dialog when vcp missing`() {
        val validVideoFile = File(context.cacheDir, "step5_nav_clip.mp4").apply {
            writeText("mp4-bytes")
        }
        var deletedVcpFile: File? = null

        runBlocking {
            repository.saveTextToVideoProject(
                TextToVideoProject(
                    id = "ttv_nav_99",
                    title = "Persisted Orbital Tale",
                    rawPrompt = "Astronaut repairs solar array above Earth",
                    promptCategory = VideoPromptCategory.CINEMATIC,
                    visualStyle = VideoVisualStyle.CINEMATIC,
                    aspectRatio = TtvAspectRatio.PORTRAIT_9_16
                )
            )
            val savedVcp = (
                repository.saveVcpProject(
                    VisionCutProjectData(
                        id = "vcp_vanished_1",
                        name = "Vanished Cut",
                        createdTimeMs = 1_700_000_000_000L,
                        lastModifiedMs = 1_700_000_005_000L,
                        videoUri = Uri.fromFile(validVideoFile).toString(),
                        videoDurationMs = 10_000L,
                        filePath = ""
                    ),
                    syncToRoom = false
                ) as RepositoryResult.Success
            ).data
            deletedVcpFile = File(savedVcp.filePath)
        }

        composeTestRule.setContent {
            VisionCutTheme {
                AppNavigation(
                    initialScreen = AppScreen.MAIN,
                    initialNavTab = NavTab.PROJECTS,
                    repository = repository
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("projects_list").fetchSemanticsNodes().isNotEmpty() &&
                composeTestRule.onAllNodesWithText("Persisted Orbital Tale").fetchSemanticsNodes().isNotEmpty()
        }

        // Delete the .vcp file behind the UI's back, then scroll to it and tap it -> must show error dialog instead of opening demo timeline
        assertTrue(deletedVcpFile?.delete() == true)
        composeTestRule.onNodeWithTag("projects_list").performScrollToNode(hasTestTag("project_card_vcp_vanished_1"))
        composeTestRule.onNodeWithTag("project_card_vcp_vanished_1").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("project_open_error_message").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("project_open_error_message").assertIsDisplayed()
        composeTestRule.onNodeWithTag("project_error_dismiss_btn").performClick()

        // Tap saved TTV project -> must open TextToVideoScreen with loaded saved prompt & title
        composeTestRule.onNodeWithTag("projects_list").performScrollToNode(hasTestTag("project_card_ttv_nav_99"))
        composeTestRule.onNodeWithTag("project_card_ttv_nav_99").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText("Astronaut repairs solar array above Earth").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Astronaut repairs solar array above Earth").assertIsDisplayed()
    }

    @Test
    fun `navigation opens room project with real title and no fake cyberpunk demo fallback`() {
        runBlocking {
            repository.saveUserProject(
                id = "room_timeline_77",
                title = "Documentary Rough Cut",
                durationSec = 30f,
                clipsJson = ""
            )
        }

        composeTestRule.setContent {
            VisionCutTheme {
                AppNavigation(
                    initialScreen = AppScreen.MAIN,
                    initialNavTab = NavTab.PROJECTS,
                    repository = repository
                )
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText("Documentary Rough Cut").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("project_card_room_timeline_77").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText("Documentary Rough Cut").fetchSemanticsNodes().isNotEmpty() &&
                composeTestRule.onAllNodesWithTag("project_card_room_timeline_77").fetchSemanticsNodes().isEmpty()
        }
        composeTestRule.onNodeWithText("Documentary Rough Cut").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("Cyberpunk Neo City Vlog").fetchSemanticsNodes().isEmpty())
    }
}
