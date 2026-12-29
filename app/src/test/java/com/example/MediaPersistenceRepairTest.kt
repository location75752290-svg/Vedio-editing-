package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.ProjectCutItem
import com.example.domain.model.VisionCutProjectData
import com.example.engine.AudioClipItem
import com.example.engine.AudioStudioConfig
import com.example.engine.AudioTrackItem
import com.example.engine.MediaUriManager
import com.example.engine.MediaUriStatus
import com.example.engine.MotionTrackingConfig
import com.example.engine.ProjectFileManager
import com.example.engine.TrackedAttachmentItem
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.theme.VisionCutTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w393dp-h851dp-xxhdpi")
class MediaPersistenceRepairTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempDir = File(context.cacheDir, "media_repair_${System.nanoTime()}").apply { mkdirs() }
        Robolectric.setupContentProvider(FakeMediaTestProvider::class.java, FakeMediaTestProvider.AUTHORITY)
        FakeMediaTestProvider.openMode = FakeMediaTestProvider.Mode.VALID
        FakeMediaTestProvider.backingFile = null
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
        FakeMediaTestProvider.backingFile = null
        val copiedDir = File(context.filesDir, MediaUriManager.APP_MEDIA_DIR_NAME)
        if (copiedDir.exists()) copiedDir.deleteRecursively()
    }

    @Test
    fun persistOrCopyMediaUri_nonPersistableSmallFile_copiesLocallyAndKeepsOriginal() = runBlocking {
        val payload = ByteArray(2048) { (it % 127).toByte() }
        val original = File(tempDir, "shared_clip.mp4").apply { writeBytes(payload) }
        FakeMediaTestProvider.backingFile = original
        FakeMediaTestProvider.reportedName = "shared_clip.mp4"
        FakeMediaTestProvider.reportedSize = payload.size.toLong()
        FakeMediaTestProvider.openMode = FakeMediaTestProvider.Mode.VALID

        val contentUri = Uri.parse("content://${FakeMediaTestProvider.AUTHORITY}/video/shared_1")
        val result = MediaUriManager.persistOrCopyMediaUriInternal(
            context = context,
            uri = contentUri,
            preferredSubdir = "video",
            persistPermission = { _, _ -> false }
        )

        assertTrue("Expected fallback local copy to succeed", result.isPersisted)
        assertTrue("Expected copiedToAppStorage=true", result.copiedToAppStorage)
        assertEquals("file", result.effectiveUri.scheme)
        assertTrue("Original must remain untouched", original.exists() && original.length() == payload.size.toLong())
        assertTrue(MediaUriManager.validateMediaUri(context, result.effectiveUri.toString()).isAccessible)
    }

    @Test
    fun persistOrCopyMediaUri_nonPersistableOver250Mb_blocksTempUriAndCleansTempFiles() = runBlocking {
        val original = File(tempDir, "huge_clip.mp4").apply { writeBytes(ByteArray(1024) { 3 }) }
        FakeMediaTestProvider.backingFile = original
        FakeMediaTestProvider.reportedName = "huge_clip.mp4"
        FakeMediaTestProvider.reportedSize = MediaUriManager.MAX_IMPORT_COPY_BYTES + 1024L
        FakeMediaTestProvider.openMode = FakeMediaTestProvider.Mode.VALID

        val contentUri = Uri.parse("content://${FakeMediaTestProvider.AUTHORITY}/video/huge_1")
        val result = MediaUriManager.persistOrCopyMediaUriInternal(
            context = context,
            uri = contentUri,
            preferredSubdir = "video",
            persistPermission = { _, _ -> false }
        )

        assertFalse("Oversized non-persistable URI must NOT report isPersisted=true", result.isPersisted)
        assertFalse("Oversized file must NOT be copied", result.copiedToAppStorage)
        assertTrue(
            "Warning must explain the 250 MB limit",
            result.warningMessage?.contains("250 MB") == true
        )
        assertTrue("Original must remain untouched", original.exists())
        val copiedDir = File(context.filesDir, "${MediaUriManager.APP_MEDIA_DIR_NAME}/video")
        assertTrue(
            "No partial .tmp files should remain",
            copiedDir.listFiles { f -> f.name.endsWith(".tmp") }.isNullOrEmpty()
        )
    }

    @Test
    fun collectReferencedMediaUris_includesPipFreezeTrackingAndAudioStudioRefs() {
        val pipUri = "file:///data/user/0/com.visioncutai.editor/files/Documents/VisionCutAI/Media/images/pip.png"
        val freezeUri = "file:///data/user/0/com.visioncutai.editor/files/Documents/VisionCutAI/Media/images/freeze.png"
        val topTrackImg = "file:///data/user/0/com.visioncutai.editor/files/Documents/VisionCutAI/Media/images/track_top.png"
        val cutTrackImg = "file:///data/user/0/com.visioncutai.editor/files/Documents/VisionCutAI/Media/images/track_cut.png"
        val topAudioUri = "file:///data/user/0/com.visioncutai.editor/files/Documents/VisionCutAI/Media/audio/top_sfx.wav"
        val cutAudioUri = "file:///data/user/0/com.visioncutai.editor/files/Documents/VisionCutAI/Media/audio/cut_vo.wav"

        val project = VisionCutProjectData(
            id = "proj_refs",
            name = "Refs",
            createdTimeMs = 1L,
            lastModifiedMs = 1L,
            videoUri = "file:///primary.mp4",
            videoDurationMs = 5000L,
            pipOverlayUri = pipUri,
            freezeFrameUri = freezeUri,
            motionTracking = MotionTrackingConfig(
                attachments = listOf(TrackedAttachmentItem(id = "a1", imageUri = topTrackImg))
            ),
            audioStudio = AudioStudioConfig(
                tracks = listOf(
                    AudioTrackItem(
                        name = "SFX",
                        clips = listOf(AudioClipItem(title = "Whoosh", uri = topAudioUri))
                    )
                )
            ),
            cuts = listOf(
                ProjectCutItem(
                    id = "c1",
                    startMs = 0L,
                    endMs = 5000L,
                    motionTracking = MotionTrackingConfig(
                        attachments = listOf(TrackedAttachmentItem(id = "a2", imageUri = cutTrackImg))
                    ),
                    audioStudio = AudioStudioConfig(
                        tracks = listOf(
                            AudioTrackItem(
                                name = "VO",
                                clips = listOf(AudioClipItem(title = "Voice", uri = cutAudioUri))
                            )
                        )
                    )
                )
            )
        )

        val collected = ProjectFileManager.collectReferencedMediaUris(project)
        assertTrue(pipUri in collected)
        assertTrue(freezeUri in collected)
        assertTrue(topTrackImg in collected)
        assertTrue(cutTrackImg in collected)
        assertTrue(topAudioUri in collected)
        assertTrue(cutAudioUri in collected)
    }

    @Test
    fun deleteUnusedAppCopiedMedia_protectsSecondaryFilesStillReferencedByOtherProject() = runBlocking {
        val imagesDir = File(context.filesDir, "${MediaUriManager.APP_MEDIA_DIR_NAME}/images").apply { mkdirs() }
        val audioDir = File(context.filesDir, "${MediaUriManager.APP_MEDIA_DIR_NAME}/audio").apply { mkdirs() }
        val sharedPip = File(imagesDir, "shared_pip.png").apply { writeBytes(ByteArray(128) { 1 }) }
        val sharedTrack = File(imagesDir, "shared_track.png").apply { writeBytes(ByteArray(128) { 2 }) }
        val sharedAudio = File(audioDir, "shared_vo.wav").apply { writeBytes(ByteArray(128) { 3 }) }
        val unusedFreeze = File(imagesDir, "unused_freeze.png").apply { writeBytes(ByteArray(128) { 4 }) }

        val remainingProject = VisionCutProjectData(
            id = "proj_keep",
            name = "Keep",
            createdTimeMs = 1L,
            lastModifiedMs = 1L,
            videoUri = "",
            videoDurationMs = 1000L,
            pipOverlayUri = Uri.fromFile(sharedPip).toString(),
            cuts = listOf(
                ProjectCutItem(
                    id = "c1",
                    startMs = 0L,
                    endMs = 1000L,
                    motionTracking = MotionTrackingConfig(
                        attachments = listOf(TrackedAttachmentItem(id = "att", imageUri = Uri.fromFile(sharedTrack).toString()))
                    ),
                    audioStudio = AudioStudioConfig(
                        tracks = listOf(
                            AudioTrackItem(
                                name = "VO",
                                clips = listOf(AudioClipItem(title = "VO", uri = Uri.fromFile(sharedAudio).toString()))
                            )
                        )
                    )
                )
            )
        )

        val candidates = setOf(
            Uri.fromFile(sharedPip).toString(),
            Uri.fromFile(sharedTrack).toString(),
            Uri.fromFile(sharedAudio).toString(),
            Uri.fromFile(unusedFreeze).toString()
        )
        val activeRefs = ProjectFileManager.collectReferencedMediaUris(remainingProject)
        val deletedCount = MediaUriManager.deleteUnusedAppCopiedMedia(context, candidates, activeRefs)

        assertEquals(1, deletedCount)
        assertTrue("Shared PiP must NOT be deleted", sharedPip.exists())
        assertTrue("Shared tracking image must NOT be deleted", sharedTrack.exists())
        assertTrue("Shared audio studio clip must NOT be deleted", sharedAudio.exists())
        assertFalse("Unreferenced copied file should be deleted", unusedFreeze.exists())
    }

    @Test
    fun relinkAndReopen_persistsUpdatedVideoUriAndPreservesEdits() = runBlocking {
        val missing = File(tempDir, "gone.mp4")
        val replacement = File(tempDir, "new_valid.mp4").apply { writeBytes(ByteArray(512) { 8 }) }

        val original = VisionCutProjectData(
            id = "proj_reopen_repair",
            name = "Repair Reopen",
            createdTimeMs = 1000L,
            lastModifiedMs = 1000L,
            videoUri = Uri.fromFile(missing).toString(),
            videoName = "gone.mp4",
            videoDurationMs = 12000L,
            speed = 1.5f
        )
        ProjectFileManager.saveProject(context, original)
        assertEquals(MediaUriStatus.NOT_FOUND, MediaUriManager.validateMediaUri(context, original.videoUri).status)

        val relinked = ProjectFileManager.replacePrimaryVideoAndSave(
            context = context,
            project = original,
            newVideoUri = Uri.fromFile(replacement).toString(),
            newVideoName = "new_valid.mp4",
            newVideoDurationMs = 12000L
        )
        val reopened = ProjectFileManager.loadProjectFromFile(File(relinked.filePath))
        assertTrue(reopened != null)
        assertEquals(Uri.fromFile(replacement).toString(), reopened!!.videoUri)
        assertEquals(1.5f, reopened.speed, 0.001f)
        assertTrue(MediaUriManager.validateMediaUri(context, reopened.videoUri).isAccessible)
    }

    @Test
    fun emptyProject_showsChooseMediaInsteadOfBlockingMissingVideoDialog() {
        val emptyStoryboardProject = VisionCutProjectData(
            id = "proj_empty_storyboard",
            name = "Empty Storyboard",
            createdTimeMs = 1000L,
            lastModifiedMs = 1000L,
            videoUri = "",
            videoName = "",
            videoDurationMs = 0L
        )

        composeTestRule.setContent {
            VisionCutTheme {
                VideoEditorScreen(
                    videoUri = null,
                    fileName = "Empty Storyboard",
                    initialProjectData = emptyStoryboardProject,
                    onNavigateBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("video_preview_empty_state").assertIsDisplayed()
        composeTestRule.onNodeWithTag("empty_state_choose_media_btn").assertIsDisplayed()
        assertTrue(
            "Empty project must NOT show blocking missing-video dialog",
            composeTestRule.onAllNodesWithText("Video file missing or inaccessible", substring = true)
                .fetchSemanticsNodes()
                .isEmpty()
        )
    }

    @Test
    fun genuinelyMissingVideoUri_stillShowsMissingVideoDialog() {
        val missingUri = Uri.fromFile(File(tempDir, "definitely_deleted.mp4"))
        composeTestRule.setContent {
            VisionCutTheme {
                VideoEditorScreen(
                    videoUri = missingUri,
                    fileName = "definitely_deleted.mp4",
                    onNavigateBack = {}
                )
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 3_000L) {
            composeTestRule.onAllNodesWithText("Video file missing or inaccessible", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }
}
