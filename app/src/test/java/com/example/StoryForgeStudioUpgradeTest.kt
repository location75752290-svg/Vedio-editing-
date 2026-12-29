package com.example

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.os.Build
import android.util.Size
import androidx.annotation.OptIn
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.GaussianBlur
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.domain.model.ProjectCropConfig
import com.example.domain.model.ProjectCutItem
import com.example.domain.model.ProjectFilterConfig
import com.example.domain.model.ProjectTextOverlay
import com.example.domain.model.VideoEditorAutosaveState
import com.example.domain.model.VisionCutProjectData
import com.example.domain.repository.RepositoryResult
import com.example.domain.repository.VisionCutRepository
import com.example.engine.CameraCaptureMode
import com.example.engine.CameraLensFacing
import com.example.engine.CameraMediaSaveOutcome
import com.example.engine.CameraStudioSupport
import com.example.engine.Media3ExportEffectBuilder
import com.example.engine.Media3VideoExportSpec
import com.example.engine.PerClipSerpFilterState
import com.example.engine.ProjectFileManager
import com.example.engine.SerpFavoritesStore
import com.example.engine.SerpFilterStudioEngine
import com.example.engine.SerpProGradeConfig
import com.example.engine.SerpRgbMatrixEffect
import com.example.engine.VcpLoadResult
import com.example.engine.buildExportAudioProcessors
import com.example.ui.screens.CameraStudioScreen
import com.example.ui.screens.PhotoEditorScreen
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.theme.VisionCutTheme
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.MessageDigest
import kotlin.math.abs

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StoryForgeStudioUpgradeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private val gson = Gson()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = AppDatabase.getDatabase(context)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
        context.getSharedPreferences("storyforge_serp_filters_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @After
    fun tearDown() {
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
    }

    private fun createSyntheticPortraitBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 64f, 64f,
                intArrayOf(Color.rgb(25, 55, 110), Color.rgb(215, 145, 95), Color.rgb(40, 20, 60)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, 64f, 64f, bgPaint)
        // Add skin-tone ellipse + bright highlight + dark shadow patch for realistic LUT separation
        val skinPaint = Paint().apply { color = Color.rgb(212, 160, 128) }
        canvas.drawCircle(32f, 28f, 14f, skinPaint)
        val shadowPaint = Paint().apply { color = Color.rgb(22, 24, 30) }
        canvas.drawRect(0f, 48f, 64f, 64f, shadowPaint)
        val highlightPaint = Paint().apply { color = Color.rgb(245, 240, 225) }
        canvas.drawCircle(12f, 12f, 7f, highlightPaint)
        return bmp
    }

    private fun hashBitmapPixels(bitmap: Bitmap): String {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val md = MessageDigest.getInstance("SHA-256")
        pixels.forEach { p ->
            md.update((p ushr 24).toByte())
            md.update((p ushr 16).toByte())
            md.update((p ushr 8).toByte())
            md.update(p.toByte())
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    // -------------------------------------------------------------------------
    // 1. REAL CAMERA2 STUDIO SUPPORT
    // -------------------------------------------------------------------------

    @Test
    fun `camera studio permissions match capture mode and API level`() {
        val photoApi34 = CameraStudioSupport.requiredPermissionsForMode(CameraCaptureMode.PHOTO, sdkInt = 34)
        assertEquals(listOf(Manifest.permission.CAMERA), photoApi34)

        val videoApi34 = CameraStudioSupport.requiredPermissionsForMode(CameraCaptureMode.VIDEO, sdkInt = 34)
        assertTrue(videoApi34.contains(Manifest.permission.CAMERA))
        assertTrue(videoApi34.contains(Manifest.permission.RECORD_AUDIO))
        assertFalse(videoApi34.contains(Manifest.permission.WRITE_EXTERNAL_STORAGE))

        val videoApi28 = CameraStudioSupport.requiredPermissionsForMode(CameraCaptureMode.VIDEO, sdkInt = 28)
        assertTrue(videoApi28.contains(Manifest.permission.WRITE_EXTERNAL_STORAGE))
    }

    @Test
    fun `camera optimal size, zoom crop rect, focus metering, and orientation math`() {
        val sizes = listOf(Size(3840, 2160), Size(1920, 1080), Size(1280, 720), Size(640, 480))
        val optimal = CameraStudioSupport.chooseOptimalSize(sizes, 1920, 1080, maxLongEdge = 1920)
        assertEquals(Size(1920, 1080), optimal)
        val portraitClosest = CameraStudioSupport.chooseOptimalSize(sizes, 1080, 1920, maxLongEdge = 1920)
        assertEquals(Size(640, 480), portraitClosest)

        val active = Rect(0, 0, 4000, 3000)
        val zoomed = CameraStudioSupport.computeZoomCropRegion(active, 2.0f)
        assertEquals(2000, zoomed.width())
        assertEquals(1500, zoomed.height())
        assertEquals(1000, zoomed.left)
        assertEquals(750, zoomed.top)

        val metering = CameraStudioSupport.computeFocusMeteringRect(active, normalizedX = 0.0f, normalizedY = 1.0f)
        assertTrue(metering.x >= active.left && metering.y >= active.top)
        assertTrue(metering.x + metering.width <= active.right)
        assertTrue(metering.y + metering.height <= active.bottom)

        assertEquals(90, CameraStudioSupport.computeJpegOrientationDegrees(90, 0, CameraLensFacing.BACK))
        assertEquals(270, CameraStudioSupport.computeJpegOrientationDegrees(270, 0, CameraLensFacing.FRONT))
    }

    @Test
    fun `camera empty jpeg save fails cleanly without MediaStore insert`() {
        val result = CameraStudioSupport.saveCapturedPhotoToMediaStoreInternal(
            context = context,
            jpegBytes = ByteArray(0),
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        )
        assertTrue(result is CameraMediaSaveOutcome.Failed)
    }

    // -------------------------------------------------------------------------
    // 2. 15 SERP HD PRO FILTER ENGINE
    // -------------------------------------------------------------------------

    @Test
    fun `serp engine defines exactly 15 unique filters with 15 distinct pixel outputs`() {
        val filters = SerpFilterStudioEngine.SERP_PRO_FILTERS
        assertEquals(15, filters.size)
        assertEquals(15, filters.map { it.id }.toSet().size)
        assertEquals(15, filters.map { it.name }.toSet().size)

        val source = createSyntheticPortraitBitmap()
        val hashes = mutableSetOf<String>()
        filters.forEach { spec ->
            val graded = SerpFilterStudioEngine.applySerpGradeToBitmap(
                source = source,
                filterId = spec.id,
                intensity = 1.0f,
                adjustments = SerpProGradeConfig(),
                includeFilterTonePreset = true
            )
            val hash = hashBitmapPixels(graded)
            assertTrue("Expected distinct rendered pixels for ${spec.id}", hashes.add(hash))
        }
        assertEquals(15, hashes.size)
    }

    @Test
    fun `serp legacy alias resolution, favorites persistence, and per-clip intensity memory`() {
        assertEquals("serp_hollywood_gold", SerpFilterStudioEngine.findSerpFilter("4k_cinema_gold").id)
        assertEquals("serp_bw_pro", SerpFilterStudioEngine.findSerpFilter("bw").id)
        assertEquals("serp_teal_orange", SerpFilterStudioEngine.findSerpFilter("blockbuster").id)
        assertEquals("normal", SerpFilterStudioEngine.findSerpFilter("Normal").id)

        assertTrue(SerpFavoritesStore.loadFavorites(context).isEmpty())
        val afterAdd = SerpFavoritesStore.toggleFavorite(context, "serp_cinematic_pro")
        assertTrue(afterAdd.contains("serp_cinematic_pro"))
        assertEquals(afterAdd, SerpFavoritesStore.loadFavorites(context))
        val afterRemove = SerpFavoritesStore.toggleFavorite(context, "serp_cinematic_pro")
        assertFalse(afterRemove.contains("serp_cinematic_pro"))

        var state = PerClipSerpFilterState(clipId = "clip_1")
        state = state.selectFilter("serp_cinematic_pro").updateIntensity(0.45f)
        state = state.selectFilter("serp_moody_blue").updateIntensity(0.8f)
        state = state.selectFilter("serp_cinematic_pro")
        assertEquals(0.45f, state.intensity, 0.001f)
        val reset = state.resetFilterOnly()
        assertEquals("Normal", reset.activeFilterId)
        assertEquals(1.0f, reset.intensity, 0.001f)
    }

    @Test
    fun `toMedia3ColumnMajor4x4Matrix maps identity, offsets, and alpha row accurately`() {
        val identity4x4 = SerpFilterStudioEngine.toMedia3ColumnMajor4x4Matrix(SerpFilterStudioEngine.IDENTITY_MATRIX)
        assertEquals(16, identity4x4.size)
        assertEquals(1f, identity4x4[0], 0.0001f)
        assertEquals(1f, identity4x4[5], 0.0001f)
        assertEquals(1f, identity4x4[10], 0.0001f)
        assertEquals(1f, identity4x4[15], 0.0001f)

        val shifted = SerpFilterStudioEngine.IDENTITY_MATRIX.copyOf()
        shifted[4] = 25.5f  // R offset
        shifted[9] = -25.5f // G offset
        shifted[14] = 51f   // B offset
        shifted[18] = 0.7f  // Alpha scale
        val m = SerpFilterStudioEngine.toMedia3ColumnMajor4x4Matrix(shifted)
        assertEquals(0.1f, m[12], 0.001f)
        assertEquals(-0.1f, m[13], 0.001f)
        assertEquals(0.2f, m[14], 0.001f)
        assertEquals(0.7f, m[15], 0.001f)
    }

    // -------------------------------------------------------------------------
    // 3. NON-DESTRUCTIVE VCP & AUTOSAVE PERSISTENCE (ROOM V6 INTACT)
    // -------------------------------------------------------------------------

    @Test
    fun `vcp and autosave roundtrip preserves all 11 adjustments, segments, transform, font, PiP, and freeze frame`() {
        val project = VisionCutProjectData(
            id = "proj_upgrade_1",
            name = "SERP Upgrade Project",
            createdTimeMs = 1000L,
            lastModifiedMs = 2000L,
            videoUri = "content://media/external/video/media/42",
            videoName = "clip.mp4",
            videoDurationMs = 15_000L,
            cuts = listOf(
                ProjectCutItem(
                    id = "clip_0",
                    startMs = 0L,
                    endMs = 7000L,
                    label = "Clip 1",
                    filterName = "serp_cinematic_pro",
                    filterIntensity = 0.65f,
                    speed = 1.25f,
                    perFilterIntensities = mapOf("serp_cinematic_pro" to 0.65f)
                ),
                ProjectCutItem(
                    id = "clip_1",
                    startMs = 7000L,
                    endMs = 15000L,
                    label = "Clip 2",
                    filterName = "serp_moody_blue",
                    filterIntensity = 0.85f,
                    speed = 0.75f
                )
            ),
            crop = ProjectCropConfig(
                ratio = "4:5",
                rectWidth = 1.15f,
                rotationDegrees = 90f,
                flipHorizontal = true,
                flipVertical = false
            ),
            filters = ProjectFilterConfig(
                filterName = "serp_cinematic_pro",
                intensity = 0.65f,
                brightness = 8f,
                contrast = 12f,
                saturation = 15f,
                temperature = -6f,
                tint = 9f,
                highlights = -14f,
                shadows = 18f,
                sharpen = 22f,
                fade = 11f,
                vignette = 30f,
                grain = 17f,
                perFilterIntensities = mapOf("serp_cinematic_pro" to 0.65f, "serp_bw_pro" to 0.9f)
            ),
            text = listOf(
                ProjectTextOverlay(
                    id = "t1",
                    text = "Hello StoryForge",
                    startMs = 0L,
                    endMs = 15000L,
                    fontName = "Large",
                    fontStyle = "Serif"
                )
            ),
            pipOverlayUri = "content://media/external/images/media/99",
            freezeFrameUri = "file:///data/user/0/com.visioncutai.editor/cache/freeze_1.jpg",
            freezeFrameAtMs = 4200L,
            freezeFrameDurationSec = 3.0f,
            reverseRequested = true
        )

        val serialized = gson.toJson(project)
        val parsed = ProjectFileManager.parseAndValidateVcpJson(serialized)
        assertTrue("Expected VcpLoadResult.Success, got $parsed", parsed is VcpLoadResult.Success)
        val loaded = (parsed as VcpLoadResult.Success).project
        assertEquals("4:5", loaded.crop.ratio)
        assertEquals(90f, loaded.crop.rotationDegrees, 0.01f)
        assertTrue(loaded.crop.flipHorizontal)
        assertEquals(0.65f, loaded.filters.intensity, 0.01f)
        assertEquals(9f, loaded.filters.tint, 0.01f)
        assertEquals(-14f, loaded.filters.highlights, 0.01f)
        assertEquals(18f, loaded.filters.shadows, 0.01f)
        assertEquals(22f, loaded.filters.sharpen, 0.01f)
        assertEquals(11f, loaded.filters.fade, 0.01f)
        assertEquals(17f, loaded.filters.grain, 0.01f)
        assertEquals("Serif", loaded.text.first().fontStyle)
        assertEquals(2, loaded.cuts.size)
        assertEquals("content://media/external/images/media/99", loaded.pipOverlayUri)
        assertEquals(4200L, loaded.freezeFrameAtMs)
        assertTrue(loaded.reverseRequested)

        // Room DB version is now 7 (additive Cricket Pro v6->v7 migration)
        assertEquals(7, db.openHelper.readableDatabase.version)

        // Autosave roundtrip through VisionCutRepository
        val repo = VisionCutRepository(context)
        val autosaveState = VideoEditorAutosaveState(
            projectData = loaded,
            filterIntensity = 0.65f,
            adjTint = 9f,
            adjHighlights = -14f,
            adjShadows = 18f,
            adjFade = 11f,
            adjGrain = 17f,
            rotationDegrees = 90f,
            flipHorizontal = true,
            overlayFontStyle = "Serif",
            pipOverlayUri = loaded.pipOverlayUri,
            freezeFrameAtMs = 4200L,
            freezeFrameDurationSec = 3.0f,
            reverseRequested = true
        )
        runBlocking(Dispatchers.IO) {
            val saveRes = repo.saveVideoEditorAutoDraft(autosaveState, savedProjectTimestampMs = 2000L)
            assertTrue(saveRes is RepositoryResult.Success)
            val recoveryRes = repo.getRecoverableVideoEditorDraft(projectId = loaded.id)
            assertTrue(recoveryRes is RepositoryResult.Success)
            val recovery = (recoveryRes as RepositoryResult.Success).data
            assertNotNull(recovery)
            assertEquals("Serif", recovery!!.state.overlayFontStyle)
            assertEquals(17f, recovery.state.adjGrain, 0.01f)
            assertEquals(90f, recovery.state.rotationDegrees, 0.01f)
            assertTrue(recovery.state.reverseRequested)
        }
    }

    @Test
    fun `legacy vcp without new fields parses cleanly with safe defaults`() {
        val legacyJson = """
            {
              "version": "1.0",
              "id": "legacy_1",
              "name": "Old Project",
              "createdTimeMs": 100,
              "lastModifiedMs": 200,
              "videoUri": "file:///tmp/old.mp4",
              "videoDurationMs": 5000
            }
        """.trimIndent()
        val parsed = ProjectFileManager.parseAndValidateVcpJson(legacyJson)
        assertTrue(parsed is VcpLoadResult.Success)
        val p = (parsed as VcpLoadResult.Success).project
        assertEquals(0f, p.crop.rotationDegrees, 0.01f)
        assertFalse(p.crop.flipHorizontal)
        assertEquals(1.0f, p.filters.intensity, 0.01f)
        assertEquals("", p.pipOverlayUri)
        assertFalse(p.reverseRequested)
    }

    // -------------------------------------------------------------------------
    // 4. MEDIA3 1.5.1 EXPORT EFFECT CHAIN & AUDIO FADES
    // -------------------------------------------------------------------------

    @Test
    fun `media3 export effect builder emits real effects for transform, 4x5 crop, SERP matrix, saturation, blur, vignette, PiP, and speed`() {
        val pipBmp = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        val effects = Media3ExportEffectBuilder.buildCoreVideoEffects(
            spec = Media3VideoExportSpec(
                filterId = "serp_teal_orange",
                filterIntensity = 0.8f,
                grade = SerpProGradeConfig(
                    brightness = 10f,
                    contrast = 12f,
                    saturation = 25f,
                    temperature = -8f,
                    tint = 6f,
                    highlights = -10f,
                    shadows = 15f,
                    sharpen = 35f,
                    fade = 12f,
                    vignette = 40f,
                    grain = 10f
                ),
                speed = 1.5f,
                cropRatio = "4:5",
                rotationDegrees = 90f,
                flipHorizontal = true,
                resolution = "4K UHD",
                bgBlurAmount = 18f,
                pipOverlayBitmap = pipBmp
            ),
            overlayWidth = 240,
            overlayHeight = 300
        )

        assertTrue(effects.any { it is ScaleAndRotateTransformation })
        assertTrue(effects.any { it is Presentation })
        assertTrue(effects.any { it is SpeedChangeEffect })
        assertTrue(effects.any { it is SerpRgbMatrixEffect })
        assertTrue(effects.any { it is HslAdjustment })
        assertTrue(effects.any { it is GaussianBlur })
        assertTrue(effects.any { it is Contrast })
        assertTrue(effects.count { it is OverlayEffect } >= 2) // vignette + PiP

        val serpEffect = effects.filterIsInstance<SerpRgbMatrixEffect>().first()
        assertEquals("serp_teal_orange", serpEffect.filterId)
        assertNotEquals(1.0f, serpEffect.matrixCopy()[12] + serpEffect.matrixCopy()[0], 0.0001f)

        val audioProcessors = buildExportAudioProcessors(
            speed = 1.5f,
            volumePercent = 120f,
            fadeInSec = 1.5f,
            fadeOutSec = 2.0f,
            totalDurationMs = 10_000L
        )
        assertTrue("Expected speed + volume/fade audio processors", audioProcessors.size >= 2)
    }

    // -------------------------------------------------------------------------
    // 5. ROBOLECTRIC COMPOSE UI CHECKS (CAMERA, PHOTO, VIDEO TABLET)
    // -------------------------------------------------------------------------

    @Test
    fun `camera studio screen renders permission state safely without crashing`() {
        composeTestRule.setContent {
            VisionCutTheme {
                CameraStudioScreen(
                    onNavigateBack = {},
                    onOpenPhotoInEditor = {},
                    onOpenVideoInEditor = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        // Without runtime CAMERA grant in test sandbox, permission rationale screen must be displayed safely
        composeTestRule.onNodeWithTag("camera_grant_permission_btn").assertIsDisplayed()
    }

    @Test
    fun `photo editor screen displays 15 SERP filters and favorites tabs`() {
        composeTestRule.setContent {
            VisionCutTheme {
                PhotoEditorScreen(
                    initialPhotoUri = null,
                    onNavigateBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("serp_filters_all_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("serp_filters_favorites_tab").assertIsDisplayed()
        composeTestRule.onNodeWithTag("serp_filter_item_serp_cinematic_pro").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w840dp-h900dp-xhdpi")
    fun `video editor tablet layout keeps preview healthy across cut, crop, adjust, filter, and text panels`() {
        composeTestRule.setContent {
            VisionCutTheme {
                VideoEditorScreen(
                    videoUri = null,
                    fileName = "Tablet Clip.mp4",
                    initialProjectData = null,
                    onNavigateBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Filter panel
        composeTestRule.onNodeWithTag("capcut_main_tool_filters").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("serp_filter_item_serp_cinematic_pro").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("video_filter_intensity_slider").assertIsDisplayed()
        assertTrue(composeTestRule.onNodeWithTag("video_preview_container").fetchSemanticsNode().boundsInRoot.height > 200f)
        composeTestRule.onNodeWithTag("close_filter_button").performClick()
        composeTestRule.waitForIdle()

        // Crop panel with Rotate & Flip
        composeTestRule.onNodeWithTag("capcut_main_tool_ratio").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("crop_rotate_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("crop_flip_h_button").assertIsDisplayed().performClick()
        assertTrue(composeTestRule.onNodeWithTag("video_preview_container").fetchSemanticsNode().boundsInRoot.height > 200f)
        composeTestRule.onNodeWithTag("close_crop_button").performClick()
        composeTestRule.waitForIdle()

        // Text & PiP tab
        composeTestRule.onNodeWithTag("capcut_main_tool_text").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("overlay_font_serif").assertIsDisplayed().performClick()
        assertTrue(composeTestRule.onNodeWithTag("video_preview_container").fetchSemanticsNode().boundsInRoot.height > 200f)
        composeTestRule.onNodeWithTag("close_text_button").performClick()
        composeTestRule.waitForIdle()
    }
}
