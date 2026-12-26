package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.engine.MediaUriManager
import com.example.engine.ProjectFileManager
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.theme.VisionCutTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * JVM + Robolectric Compose UI tests verifying responsive layout, non-collapsing preview sizing,
 * bounded scrollable tool panels, keyboard-safe editing, and panel close/apply flows across
 * VideoEditorScreen on compact phone viewports.
 *
 * Note: Actual soft-keyboard IME animations, physical multi-device touch/scroll inertia, and real
 * hardware ExoPlayer surface frame rendering remain subject to verification on physical devices.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xhdpi")
class VideoEditorResponsiveLayoutTest {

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
        cleanStorage()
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
    }

    private fun launchEditor(compactImeViewport: Boolean = false) {
        composeTestRule.setContent {
            VisionCutTheme {
                if (compactImeViewport) {
                    Box(modifier = Modifier.size(width = 360.dp, height = 380.dp)) {
                        VideoEditorScreen(
                            videoUri = null,
                            fileName = "Compact Clip.mp4",
                            initialProjectData = null,
                            onNavigateBack = {}
                        )
                    }
                } else {
                    VideoEditorScreen(
                        videoUri = null,
                        fileName = "Test Clip.mp4",
                        initialProjectData = null,
                        onNavigateBack = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun ComposeContentTestRule.nodeHeightDp(tag: String): Float {
        val px = onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.height
        return px / density.density
    }

    private fun assertPreviewHealthy(minDp: Float = 135f) {
        composeTestRule.onNodeWithTag("video_preview_container").assertIsDisplayed()
        val heightDp = composeTestRule.nodeHeightDp("video_preview_container")
        assertTrue(
            "Expected video preview height >= ${minDp}dp, got ${heightDp}dp",
            heightDp >= minDp
        )
    }

    private fun openMainTool(toolId: String) {
        composeTestRule.onNodeWithTag("capcut_main_tool_$toolId")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
    }

    private fun assertToolbarReturned() {
        composeTestRule.waitUntil(timeoutMillis = 3_000L) {
            composeTestRule.onAllNodesWithTag("capcut_main_tool_ai_director").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("capcut_main_tool_ai_director").assertIsDisplayed()
    }

    @Test
    fun `filter panel opens, applies selection, and closes without collapsing video preview`() {
        launchEditor()
        val baselineHeight = composeTestRule.nodeHeightDp("video_preview_container")
        assertTrue("Baseline preview height should be generous, was ${baselineHeight}dp", baselineHeight >= 220f)

        // 1. Open Filter panel
        openMainTool("filters")
        composeTestRule.onNodeWithTag("active_tool_panel_container").assertIsDisplayed()
        composeTestRule.onNodeWithTag("close_filter_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("apply_filter_button").assertIsDisplayed()
        assertPreviewHealthy(minDp = 140f)

        // 2. Select and apply SERP HD Pro filter
        composeTestRule.onNodeWithTag("serp_filter_item_serp_cinematic_pro").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertPreviewHealthy(minDp = 140f)

        composeTestRule.onNodeWithTag("apply_filter_button").performClick()
        composeTestRule.waitForIdle()

        // Toolbar returns & baseline preview height is restored
        assertToolbarReturned()
        composeTestRule.onNodeWithTag("capcut_main_tool_filters").performScrollTo().assertIsDisplayed()
        val restoredHeight = composeTestRule.nodeHeightDp("video_preview_container")
        assertEquals(baselineHeight, restoredHeight, 4f)
    }

    @Test
    fun `watermark cleaner opens cleanly with accessible controls and preserves preview`() {
        launchEditor()
        openMainTool("watermark")

        assertPreviewHealthy(minDp = 140f)
        composeTestRule.onNodeWithTag("active_tool_panel_container").assertIsDisplayed()
        composeTestRule.onNodeWithTag("close_tiktok_watermark_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("toggle_tiktok_watermark").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertPreviewHealthy(minDp = 140f)
        composeTestRule.onNodeWithTag("apply_tiktok_watermark_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertToolbarReturned()
        composeTestRule.onNodeWithTag("capcut_main_tool_watermark").performScrollTo().assertIsDisplayed()
        assertPreviewHealthy(minDp = 220f)
    }

    @Test
    fun `ai director modal fits screen, scrolls safely, and closes or applies cleanly`() {
        launchEditor()

        composeTestRule.onNodeWithTag("capcut_ai_director_btn").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ai_director_modal_surface").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_director_close_btn").assertIsDisplayed()

        // Wait for AI Director's analysis animation to finish so Customize and Apply All appear
        composeTestRule.waitUntil(timeoutMillis = 8_000L) {
            composeTestRule.onAllNodesWithTag("ai_director_apply_all_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_director_customize_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ai_director_apply_all_btn").assertIsDisplayed()

        // Close modal via close button
        composeTestRule.onNodeWithTag("ai_director_close_btn").performClick()
        composeTestRule.waitForIdle()
        assertTrue(composeTestRule.onAllNodesWithTag("ai_director_modal_surface").fetchSemanticsNodes().isEmpty())

        // Reopen, wait for analysis, and tap Apply All
        composeTestRule.onNodeWithTag("capcut_ai_director_btn").performClick()
        composeTestRule.waitUntil(timeoutMillis = 8_000L) {
            composeTestRule.onAllNodesWithTag("ai_director_apply_all_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("ai_director_apply_all_btn").performClick()
        composeTestRule.waitForIdle()

        assertTrue(composeTestRule.onAllNodesWithTag("ai_director_modal_surface").fetchSemanticsNodes().isEmpty())
        assertPreviewHealthy(minDp = 220f)
    }

    @Test
    fun `crop and adjust panels remain responsive and preserve video preview sizing`() {
        launchEditor()

        // Open Crop / Ratio
        openMainTool("ratio")
        assertPreviewHealthy(minDp = 140f)
        composeTestRule.onNodeWithTag("close_crop_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("crop_option_16:9").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertPreviewHealthy(minDp = 140f)

        composeTestRule.onNodeWithTag("crop_option_9:16").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertPreviewHealthy(minDp = 140f)

        composeTestRule.onNodeWithTag("apply_crop_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertToolbarReturned()

        // Open Adjust
        openMainTool("adjust")
        assertPreviewHealthy(minDp = 140f)
        composeTestRule.onNodeWithTag("close_adjust_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("apply_adjust_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertToolbarReturned()
        composeTestRule.onNodeWithTag("capcut_main_tool_adjust").performScrollTo().assertIsDisplayed()
        assertPreviewHealthy(minDp = 220f)
    }

    @Test
    fun `text and caption panels keep preview visible and close cleanly`() {
        launchEditor()

        // Text panel
        openMainTool("text")
        assertPreviewHealthy(minDp = 140f)
        composeTestRule.onNodeWithTag("close_text_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("overlay_text_field").assertIsDisplayed()
            .performTextReplacement("StoryForge Responsive Title")
        composeTestRule.waitForIdle()
        assertPreviewHealthy(minDp = 140f)

        composeTestRule.onNodeWithTag("apply_text_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertToolbarReturned()

        // Captions panel
        openMainTool("captions")
        assertPreviewHealthy(minDp = 140f)
        composeTestRule.onNodeWithTag("close_captions_panel_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("generate_auto_captions_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("close_captions_panel_btn").performClick()
        composeTestRule.waitForIdle()
        assertToolbarReturned()

        // Reopen Text panel to confirm entered title survived and preview stayed healthy
        openMainTool("text")
        composeTestRule.onNodeWithTag("overlay_text_field").assertTextContains("StoryForge Responsive Title")
        composeTestRule.onNodeWithTag("close_text_button").performClick()
        composeTestRule.waitForIdle()
        assertToolbarReturned()
        assertPreviewHealthy(minDp = 220f)
    }

    @Test
    fun `keyboard-constrained viewport keeps text input, apply button, and preview accessible`() {
        launchEditor(compactImeViewport = true)
        assertPreviewHealthy(minDp = 96f)

        openMainTool("text")
        composeTestRule.onNodeWithTag("video_preview_container").assertIsDisplayed()
        val previewHeight = composeTestRule.nodeHeightDp("video_preview_container")
        assertTrue(
            "Preview must not collapse under compact keyboard height, got ${previewHeight}dp",
            previewHeight >= 96f
        )

        composeTestRule.onNodeWithTag("overlay_text_field")
            .performScrollTo()
            .performTextReplacement("IME Safe Caption")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("apply_text_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertToolbarReturned()
        openMainTool("text")
        composeTestRule.onNodeWithTag("overlay_text_field").assertTextContains("IME Safe Caption")
    }

    @Test
    fun `closing every editing panel returns to toolbar and restores full preview height`() {
        launchEditor()
        val baselineHeight = composeTestRule.nodeHeightDp("video_preview_container")

        // Apply overlay text first to verify edits survive subsequent tool open/close cycles
        openMainTool("text")
        composeTestRule.onNodeWithTag("overlay_text_field").performTextReplacement("Persistent Title")
        composeTestRule.onNodeWithTag("apply_text_button").performClick()
        composeTestRule.waitForIdle()
        assertToolbarReturned()

        val closeFlowPairs = listOf(
            "filters" to "close_filter_button",
            "watermark" to "close_tiktok_watermark_btn",
            "effects" to "close_effects_button",
            "ratio" to "close_crop_button",
            "adjust" to "close_adjust_button",
            "text" to "close_text_button",
            "captions" to "close_captions_panel_btn"
        )

        closeFlowPairs.forEach { (toolId, closeTag) ->
            openMainTool(toolId)
            assertPreviewHealthy(minDp = 140f)
            composeTestRule.onNodeWithTag(closeTag).assertIsDisplayed().performClick()
            composeTestRule.waitForIdle()

            assertToolbarReturned()
            assertEquals(baselineHeight, composeTestRule.nodeHeightDp("video_preview_container"), 4f)
        }

        // Verify persisted text edit is still intact after all close cycles
        openMainTool("text")
        composeTestRule.onNodeWithTag("overlay_text_field").assertTextContains("Persistent Title")
    }
}
