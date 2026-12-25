package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.engine.AutoCaptionEngine
import com.example.engine.CachedOverlayBitmapProvider
import com.example.engine.CaptionAnimation
import com.example.engine.CaptionItem
import com.example.engine.CaptionStyleConfig
import com.example.engine.EmptyOverlayBitmapHolder
import com.example.engine.ExportRenderSession
import com.example.engine.GalleryExportError
import com.example.engine.SketchPoint
import com.example.engine.SketchStroke
import com.example.engine.VideoAssetValidator
import com.example.engine.VideoEditorExportCoordinator
import com.example.engine.VideoEditorExportOutcome
import com.example.engine.VideoSketchEngine
import com.example.engine.VideoSketchItem
import com.example.engine.VolumeFadeAudioProcessor
import com.example.engine.WordTimestamp
import com.example.engine.buildExportAudioProcessors
import com.example.engine.computeExportOverlayDimensions
import com.example.engine.createSaturationAdjustment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * Focused JVM/Robolectric tests for StoryForge VideoEditorScreen Export Repair (Step 2 Only).
 * Covers M-EXP-01, M-EXP-07, M-EXP-10, and M-EXP-18.
 *
 * Note: Actual hardware Media3 Transformer encoding, OpenGL texture upload, and real
 * MediaMetadataRetriever/MediaExtractor validation must still be verified on a physical device.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VideoEditorExportRepairTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var tempDir: File

    @Before
    fun setUp() {
        tempDir = File(System.getProperty("java.io.tmpdir"), "ve_export_test_${System.nanoTime()}").apply {
            mkdirs()
        }
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun transformerFailure_doesNotFallbackToRawSource_andDeletesTempFile_andReturnsFailed() = runTest {
        val tempOutput = File(tempDir, "rendered_fail.mp4").apply { writeBytes("PARTIAL_BYTES".toByteArray()) }
        var gallerySaveCalled = false

        val outcome = VideoEditorExportCoordinator.runValidatedExport(
            tempOutputFile = tempOutput,
            displayName = "VisionCut_Test.mp4",
            startRender = { _, callback ->
                callback.onError("Simulated Media3 codec failure")
                object : ExportRenderSession {
                    override fun cancel() = Unit
                }
            },
            assetValidator = {
                VideoAssetValidator.ValidationResult(isValid = true, width = 1080, height = 1920, durationMs = 2000L)
            },
            saveToGallery = {
                gallerySaveCalled = true
                Result.success(Uri.parse("content://media/external/video/media/99"))
            }
        )

        assertTrue(outcome is VideoEditorExportOutcome.Failed)
        assertFalse(outcome is VideoEditorExportOutcome.Success)
        assertFalse(gallerySaveCalled)
        assertFalse(tempOutput.exists())
        val msg = (outcome as VideoEditorExportOutcome.Failed).message
        assertTrue(msg.contains("Simulated Media3 codec failure"))
    }

    @Test
    fun transformerCompletedWithInvalidOutput_failsValidation_blocksGallerySave_andDeletesTempFile() = runTest {
        val tempOutput = File(tempDir, "rendered_corrupt.mp4")
        var validatorCalled = false
        var gallerySaveCalled = false

        val outcome = VideoEditorExportCoordinator.runValidatedExport(
            tempOutputFile = tempOutput,
            displayName = "VisionCut_Corrupt.mp4",
            startRender = { outputFile, callback ->
                outputFile.writeBytes("CORRUPT_NOT_MP4".toByteArray())
                callback.onCompleted()
                object : ExportRenderSession {
                    override fun cancel() = Unit
                }
            },
            assetValidator = {
                validatorCalled = true
                VideoAssetValidator.ValidationResult(isValid = false, errorMessage = "No playable video track")
            },
            saveToGallery = {
                gallerySaveCalled = true
                Result.success(Uri.parse("content://media/external/video/media/1"))
            }
        )

        assertTrue(validatorCalled)
        assertFalse(gallerySaveCalled)
        assertTrue(outcome is VideoEditorExportOutcome.Failed)
        assertEquals(GalleryExportError.INVALID_VIDEO_ASSET, (outcome as VideoEditorExportOutcome.Failed).errorCode)
        assertFalse(tempOutput.exists())
    }

    @Test
    fun transformerCompletedWithEmptyOutput_failsWithoutGallerySave() = runTest {
        val tempOutput = File(tempDir, "rendered_empty.mp4")
        var gallerySaveCalled = false

        val outcome = VideoEditorExportCoordinator.runValidatedExport(
            tempOutputFile = tempOutput,
            displayName = "VisionCut_Empty.mp4",
            startRender = { outputFile, callback ->
                outputFile.createNewFile()
                callback.onCompleted()
                object : ExportRenderSession {
                    override fun cancel() = Unit
                }
            },
            saveToGallery = {
                gallerySaveCalled = true
                Result.success(Uri.parse("content://media/external/video/media/2"))
            }
        )

        assertFalse(gallerySaveCalled)
        assertTrue(outcome is VideoEditorExportOutcome.Failed)
        assertFalse(tempOutput.exists())
    }

    @Test
    fun validRenderedOutput_validatesBeforeGallerySave_returnsSuccess_andDeletesTempFile() = runTest {
        val tempOutput = File(tempDir, "rendered_valid.mp4")
        val callOrder = mutableListOf<String>()
        val expectedUri = Uri.parse("content://media/external/video/media/42")

        val outcome = VideoEditorExportCoordinator.runValidatedExport(
            tempOutputFile = tempOutput,
            displayName = "VisionCut_Valid.mp4",
            startRender = { outputFile, callback ->
                callOrder.add("render")
                outputFile.writeBytes("GENUINE_RENDERED_BYTES".toByteArray())
                callback.onCompleted()
                object : ExportRenderSession {
                    override fun cancel() = Unit
                }
            },
            assetValidator = {
                callOrder.add("validate")
                VideoAssetValidator.ValidationResult(isValid = true, width = 1080, height = 1920, durationMs = 4000L)
            },
            saveToGallery = { file ->
                callOrder.add("save")
                assertTrue(file.exists() && file.length() > 0L)
                Result.success(expectedUri)
            }
        )

        assertEquals(listOf("render", "validate", "save"), callOrder)
        assertTrue(outcome is VideoEditorExportOutcome.Success)
        val success = outcome as VideoEditorExportOutcome.Success
        assertEquals(expectedUri, success.contentUri)
        assertFalse(tempOutput.exists())
    }

    @Test
    fun cancellingExport_invokesRealSessionCancel_andDeletesTemporaryOutput() = runTest {
        val tempOutput = File(tempDir, "rendered_cancel.mp4")
        var sessionCancelCalls = 0
        var gallerySaveCalled = false

        val job = async {
            VideoEditorExportCoordinator.runValidatedExport(
                tempOutputFile = tempOutput,
                displayName = "VisionCut_Cancel.mp4",
                startRender = { outputFile, _ ->
                    outputFile.writeBytes("INCOMPLETE_PARTIAL_MP4".toByteArray())
                    object : ExportRenderSession {
                        override fun cancel() {
                            sessionCancelCalls++
                        }
                    }
                },
                saveToGallery = {
                    gallerySaveCalled = true
                    Result.success(Uri.parse("content://media/external/video/media/5"))
                }
            )
        }

        // Wait until temp file is created and render is waiting for completion
        while (!tempOutput.exists()) {
            delay(10)
        }

        job.cancel(CancellationException("User tapped cancel"))
        try {
            job.await()
        } catch (_: CancellationException) {
            // Expected on coroutine cancellation
        }

        assertEquals(1, sessionCancelCalls)
        assertFalse(gallerySaveCalled)
        assertFalse(tempOutput.exists())
    }

    @Test
    fun saturationAdjustment_isCreatedOnlyWhenNonZero() {
        assertNull(createSaturationAdjustment(0f))
        val positive = createSaturationAdjustment(35f)
        assertNotNull(positive)
        assertEquals(35f, positive!!.saturationAdjustment, 0.01f)
        val clampedHigh = createSaturationAdjustment(250f)
        assertEquals(100f, clampedHigh!!.saturationAdjustment, 0.01f)
        val negative = createSaturationAdjustment(-40f)
        assertEquals(-40f, negative!!.saturationAdjustment, 0.01f)
    }

    @Test
    fun audioVolumeAndFadeProcessors_scalePcmSamplesAccurately() {
        val defaultProcessors = buildExportAudioProcessors(speed = 1.0f, volumePercent = 100f)
        assertTrue(defaultProcessors.isEmpty())

        val processors = buildExportAudioProcessors(
            speed = 1.5f,
            volumePercent = 50f,
            fadeInSec = 1.0f,
            fadeOutSec = 1.0f,
            totalDurationMs = 4000L
        )
        assertEquals(2, processors.size)
        assertTrue(processors[0] is SonicAudioProcessor)
        assertTrue(processors[1] is VolumeFadeAudioProcessor)

        val volumeOnly = VolumeFadeAudioProcessor(rawVolumeGain = 0.5f)
        val fmt = AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT)
        volumeOnly.configure(fmt)
        volumeOnly.flush()
        assertTrue(volumeOnly.isActive)

        val input = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder()).apply {
            putShort(10_000)
            putShort(-8_000)
            flip()
        }
        volumeOnly.queueInput(input)
        val output = volumeOnly.output.order(ByteOrder.nativeOrder())
        assertEquals(5_000.toShort(), output.short)
        assertEquals((-4_000).toShort(), output.short)

        // Verify fade-in / steady / fade-out envelope math
        val faded = VolumeFadeAudioProcessor(
            rawVolumeGain = 1.0f,
            fadeInDurationMs = 1000L,
            fadeOutDurationMs = 1000L,
            totalDurationMs = 5000L
        )
        assertEquals(0.0f, faded.computeSampleGain(0L), 0.01f)
        assertEquals(0.5f, faded.computeSampleGain(500L), 0.01f)
        assertEquals(1.0f, faded.computeSampleGain(2500L), 0.01f)
        assertEquals(0.5f, faded.computeSampleGain(4500L), 0.01f)
        assertEquals(0.0f, faded.computeSampleGain(5000L), 0.01f)
    }

    @Test
    fun overlayDimensions_preserveOutputAspectRatio_andCap4kMemory() {
        val portrait1080 = computeExportOverlayDimensions("1080p 30fps", "9:16")
        assertTrue(abs((portrait1080.width.toFloat() / portrait1080.height) - (9f / 16f)) < 0.02f)

        val landscape1080 = computeExportOverlayDimensions("1080p 60fps", "16:9")
        assertTrue(abs((landscape1080.width.toFloat() / landscape1080.height) - (16f / 9f)) < 0.02f)

        val square720 = computeExportOverlayDimensions("720p 30fps", "1:1")
        assertEquals(720, square720.width)
        assertEquals(720, square720.height)

        val freeSource = computeExportOverlayDimensions("1080p 30fps", "Free", sourceWidth = 1280, sourceHeight = 720)
        assertTrue(abs((freeSource.width.toFloat() / freeSource.height) - (16f / 9f)) < 0.02f)

        // 4K output capped at maxLongEdge=1920 to avoid 33 MB per-layer ARGB_8888 allocations
        val uhdLandscape = computeExportOverlayDimensions("4K UHD 60fps", "16:9")
        assertEquals(1920, uhdLandscape.width)
        assertEquals(1080, uhdLandscape.height)
    }

    @Test
    fun cachedOverlayBitmapProvider_reusesUnchangedBitmap_andReallocatesOnlyOnChange() {
        val provider = CachedOverlayBitmapProvider<String> {
            Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        }

        val first = provider.getOrCreate("frame_key_1")
        val second = provider.getOrCreate("frame_key_1")
        val third = provider.getOrCreate("frame_key_1")
        assertSame(first, second)
        assertSame(first, third)
        assertEquals(1, provider.allocationCount)

        val fourth = provider.getOrCreate("frame_key_2")
        assertTrue(fourth !== first)
        assertEquals(2, provider.allocationCount)
    }

    @Test
    fun inactiveCaptionsAndSketches_reuseTinyEmptyBitmap_andKeysStayStableWithinState() {
        val captions = listOf(
            CaptionItem(
                id = "cap_1",
                startMs = 1000L,
                endMs = 3000L,
                text = "Hello World",
                words = listOf(
                    WordTimestamp("Hello", 1000L, 2000L),
                    WordTimestamp("World", 2000L, 3000L)
                )
            )
        )
        val style = CaptionStyleConfig(animation = CaptionAnimation.WORD_HIGHLIGHT)

        // Inactive frame returns shared 1x1 transparent bitmap
        assertNull(AutoCaptionEngine.captionCacheKey(captions, 200L, style, 1080, 1920))
        val emptyCaptionBmp = AutoCaptionEngine.renderCaptionBitmap(captions, 200L, style, 1080, 1920)
        assertEquals(1, emptyCaptionBmp.width)
        assertEquals(1, emptyCaptionBmp.height)
        assertSame(EmptyOverlayBitmapHolder.get(), emptyCaptionBmp)

        // Same word window produces identical cache key
        val k1 = AutoCaptionEngine.captionCacheKey(captions, 1100L, style, 608, 1080)
        val k2 = AutoCaptionEngine.captionCacheKey(captions, 1800L, style, 608, 1080)
        assertEquals(k1, k2)

        // Sketches inactive frame reuses shared 1x1 bitmap; steady window keeps identical cache key
        val sketches = listOf(
            VideoSketchItem(
                id = "sk_1",
                startTimeMs = 1000L,
                durationMs = 3000L,
                strokes = listOf(
                    SketchStroke(points = listOf(SketchPoint(0.1f, 0.1f), SketchPoint(0.5f, 0.5f)))
                )
            )
        )
        assertNull(VideoSketchEngine.sketchCacheKey(sketches, 100L, 608, 1080))
        val emptySketchBmp = VideoSketchEngine.renderSketchBitmap(sketches, 100L, 608, 1080)
        assertEquals(1, emptySketchBmp.width)
        assertEquals(1, emptySketchBmp.height)
        assertEquals(
            VideoSketchEngine.sketchCacheKey(sketches, 2000L, 608, 1080),
            VideoSketchEngine.sketchCacheKey(sketches, 2500L, 608, 1080)
        )
    }

    @Test
    fun exportProgressDialog_displaysCancelButton_andInvokesCancellation() {
        var cancelInvoked = 0
        composeTestRule.setContent {
            VideoExportProgressDialog(
                progressPercent = 42,
                statusMessage = "Encoding edited video... 42%",
                onCancel = { cancelInvoked++ }
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cancel_export_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, cancelInvoked)
    }
}
