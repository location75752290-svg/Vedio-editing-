package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkInfo
import com.example.domain.model.AiToolCategory
import com.example.domain.model.AiToolSpec
import com.example.domain.model.ExportRecord
import com.example.domain.model.ExportSettings
import com.example.domain.model.QualityStatus
import com.example.domain.model.SharePlatform
import com.example.domain.model.TextToVideoProject
import com.example.domain.model.TextToVideoScene
import com.example.domain.repository.VisionCutRepository
import com.example.engine.AIFinalCutReviewEngine
import com.example.engine.AIMasterAgent
import com.example.engine.AIToolsStudio
import com.example.engine.ExportJobData
import com.example.engine.ExportJobStatus
import com.example.engine.ExportMaster
import com.example.engine.GALLERY_RELATIVE_PATH
import com.example.engine.GalleryExportResult
import com.example.engine.MediaCodecVideoExporter
import com.example.engine.ProcessingState
import com.example.engine.RenderJob
import com.example.engine.RenderQueue
import com.example.engine.TextToVideoEngine
import com.example.engine.TimelineExportClipSpec
import com.example.engine.VideoAssemblyEngine
import com.example.engine.VideoEditorEngine
import com.example.engine.VideoProject
import com.example.engine.VideoQualityChecker
import com.example.engine.buildVideoShareIntent
import com.example.engine.resolveShareableExportUri
import com.example.engine.validateTimelineExportClips
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MasterRepairCampaignTest {

    private lateinit var context: Context
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempDir = File(context.cacheDir, "master_repair_test_${System.nanoTime()}").apply { mkdirs() }
        context.getSharedPreferences(ExportMaster.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        RenderQueue.clearQueue()
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
        RenderQueue.clearQueue()
        context.getSharedPreferences(ExportMaster.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    // --- Group A: ExportMaster branding, dedup, cancellation, reconciliation (M-EXP-09, M-EXP-15, M-EXP-16) ---

    @Test
    fun galleryRelativePath_isStandardizedToStoryForge() {
        assertEquals("Movies/StoryForge/", GALLERY_RELATIVE_PATH)
        assertTrue(GalleryExportResult(success = false).relativePath.endsWith("Movies/StoryForge/"))
    }

    @Test
    fun exportMaster_deduplicatesEnqueuedAndExportingJobs_butNotCompleted() {
        val master = ExportMaster.getInstance(context)
        val now = System.currentTimeMillis()
        master.registerJobForTesting(
            ExportJobData(
                id = "job_enq",
                projectId = "proj_alpha",
                projectTitle = "Alpha Cut",
                inputUriString = "file:///tmp/a.mp4",
                resolution = "1080p",
                framerate = "30fps",
                filterName = "Normal",
                status = ExportJobStatus.ENQUEUED,
                timestamp = now
            )
        )
        val dupEnq = master.findActiveDuplicateJob("proj_alpha", "Alpha Cut", "file:///tmp/a.mp4", now + 2_000L)
        assertNotNull("ENQUEUED job must be deduplicated", dupEnq)
        assertEquals("job_enq", dupEnq?.id)

        master.updateJobStatus("job_enq", ExportJobStatus.EXPORTING)
        val dupExp = master.findActiveDuplicateJob("proj_alpha", "Alpha Cut", "file:///tmp/a.mp4", now + 60_000L)
        assertNotNull("EXPORTING job must stay deduplicated even after window", dupExp)

        master.updateJobStatus("job_enq", ExportJobStatus.COMPLETED)
        val noDup = master.findActiveDuplicateJob("proj_alpha", "Alpha Cut", "file:///tmp/a.mp4", now + 1_000L)
        assertNull("COMPLETED job must not block new export", noDup)
    }

    @Test
    fun exportMaster_cancelJobsForProject_cancelsOnlyMatchingActiveJobs() {
        val master = ExportMaster.getInstance(context)
        master.registerJobForTesting(
            ExportJobData("j1", "Title A", "file:///a.mp4", "1080p", "30fps", filterName = "None", status = ExportJobStatus.ENQUEUED, projectId = "proj_1")
        )
        master.registerJobForTesting(
            ExportJobData("j2", "Title A2", "file:///a2.mp4", "1080p", "30fps", filterName = "None", status = ExportJobStatus.EXPORTING, projectId = "proj_1")
        )
        master.registerJobForTesting(
            ExportJobData("j3", "Title B", "file:///b.mp4", "1080p", "30fps", filterName = "None", status = ExportJobStatus.ENQUEUED, projectId = "proj_2")
        )

        val cancelledCount = master.cancelJobsForProject("proj_1")
        assertEquals(2, cancelledCount)

        val jobs = master.getAllJobs().associateBy { it.id }
        assertEquals(ExportJobStatus.CANCELLED, jobs["j1"]?.status)
        assertEquals(ExportJobStatus.CANCELLED, jobs["j2"]?.status)
        assertEquals(ExportJobStatus.ENQUEUED, jobs["j3"]?.status)
    }

    @Test
    fun exportMaster_reconcileActiveJobs_marksOrphanedAndTerminalStatesHonestly() {
        val master = ExportMaster.getInstance(context)
        master.registerJobForTesting(
            ExportJobData("r_orphan", "Orphan", "file:///o.mp4", "1080p", "30fps", filterName = "None", status = ExportJobStatus.EXPORTING, projectId = "p1")
        )
        master.registerJobForTesting(
            ExportJobData("r_done", "Done", "file:///d.mp4", "1080p", "30fps", filterName = "None", status = ExportJobStatus.EXPORTING, projectId = "p2")
        )
        master.registerJobForTesting(
            ExportJobData("r_cancel", "Cancel", "file:///c.mp4", "1080p", "30fps", filterName = "None", status = ExportJobStatus.ENQUEUED, projectId = "p3")
        )

        val reconciled = master.reconcileActiveJobs { jobId ->
            when (jobId) {
                "r_orphan" -> null
                "r_done" -> WorkInfo.State.SUCCEEDED
                "r_cancel" -> WorkInfo.State.CANCELLED
                else -> null
            }
        }
        assertEquals(3, reconciled)
        val jobs = master.getAllJobs().associateBy { it.id }
        assertEquals(ExportJobStatus.FAILED, jobs["r_orphan"]?.status)
        assertEquals(ExportJobStatus.COMPLETED, jobs["r_done"]?.status)
        assertEquals(ExportJobStatus.CANCELLED, jobs["r_cancel"]?.status)
    }

    @Test
    fun repositoryDeleteProject_cancelsLinkedExportMasterJobs() = runTest {
        val repo = VisionCutRepository(context)
        val projectId = "proj_delete_me"
        repo.saveTextToVideoProject(
            TextToVideoProject(
                id = projectId,
                title = "Delete Me",
                rawPrompt = "Ocean cliffs"
            )
        )

        val master = ExportMaster.getInstance(context)
        master.registerJobForTesting(
            ExportJobData("del_j1", "Delete Me", "file:///x.mp4", "1080p", "30fps", filterName = "None", status = ExportJobStatus.ENQUEUED, projectId = projectId)
        )

        repo.deleteProject(projectId)

        val job = master.getAllJobs().firstOrNull { it.id == "del_j1" }
        assertEquals(ExportJobStatus.CANCELLED, job?.status)
    }

    // --- Group A/B: Dead stubs, RenderQueue & AIMasterAgent (M-EXP-17, M-EXP-19) ---

    @Test
    @Suppress("DEPRECATION")
    fun mediaCodecVideoExporter_reportsHonestErrorWithoutSimulatedEncoding() = runTest {
        val exporter = MediaCodecVideoExporter(context)
        val first = exporter.renderAndExportVideo(
            projectTitle = "Legacy",
            platform = SharePlatform.TIKTOK,
            resolutionStr = "4K",
            framerateStr = "60fps",
            durationSeconds = 10f
        ).first()

        assertTrue(first.isError)
        assertNull(first.completedRecord)
        assertEquals(0f, first.progress, 0.001f)
    }

    @Test
    fun renderQueue_neverFabricatesProgressOrFakeContentUri() {
        var completedPath: String? = null
        var errorText: String? = null

        RenderQueue.add(
            RenderJob(
                title = "Fake Test Job",
                onComplete = { completedPath = it },
                onError = { errorText = it }
            )
        )

        val status = RenderQueue.status.value
        assertFalse(status.isRendering)
        assertEquals(0, status.progressPercent)
        assertTrue(status.completedJobs.isEmpty())
        assertEquals(1, status.rejectedJobs.size)
        assertNull(completedPath)
        assertNotNull(errorText)
        assertFalse(status.notificationText.contains("content://visioncut"))
    }

    @Test
    fun aiMasterAgent_andAllToolStubs_neverEmitFakeContentUrisOrRenderedTrue() = runTest {
        assertFalse(VideoProject().isRendered)

        val studio = AIToolsStudio()
        val clips = listOf(
            studio.textToVideo.generate("Sunset", "9:16"),
            studio.avatar.create("Aria", "Hello", "Calm"),
            studio.bgRemover.remove("in.mp4"),
            studio.voice.generate("Hi", "en", "default"),
            studio.lipSync.sync("in.mp4", "in.mp3"),
            studio.autoCut.removeSilence("in.mp4"),
            studio.colorGrade.applyLUT("in.mp4", "teal"),
            studio.captions.generate("in.mp4", "bold", "en"),
            studio.upscale.upscale("in.mp4")
        )
        clips.forEach { clip ->
            assertEquals("Tool ${clip.name} must not invent URI", "", clip.path)
            assertTrue("Tool ${clip.name} must be planned-only", clip.isPlannedOnly)
        }

        val project = AIMasterAgent().buildFromPrompt("Create a 4k sunset video with captions and voice")
        assertFalse(project.isRendered)
        assertNull(project.finalPath)
        project.clips.forEach { clip ->
            assertFalse(clip.path.startsWith("content://visioncut"))
        }
        assertTrue(RenderQueue.status.value.completedJobs.isEmpty())
    }

    @Test
    fun videoEditorEngine_legacyMethodsEmitErrorWithoutFakeUris() = runTest {
        val engine = VideoEditorEngine()
        val dummyTool = AiToolSpec(
            id = "t1",
            name = "Test Tool",
            description = "Desc",
            category = AiToolCategory.ENHANCEMENT,
            iconName = "AutoAwesome"
        )
        engine.executeAiTool(dummyTool).first()
        assertTrue(engine.engineState.value is ProcessingState.Error)

        engine.startRenderExport(ExportSettings(resolution = "4K", frameRate = 60)).first()
        assertTrue(engine.engineState.value is ProcessingState.Error)
    }

    // --- Group C: Timeline Export Validation & Real EXTRA_STREAM Share Intent (M-EXP-04) ---

    @Test
    fun timelineExportHelpers_validateClipsAndBuildRealShareIntent() {
        assertFalse(validateTimelineExportClips(emptyList(), context).isValid)

        val missingClips = listOf(TimelineExportClipSpec("c1", "Placeholder", "", 5f))
        assertFalse(validateTimelineExportClips(missingClips, context).isValid)

        val realFile = File(tempDir, "clip1.mp4").apply { writeBytes(ByteArray(2048) { 1 }) }
        val validClips = listOf(TimelineExportClipSpec("c1", "Real", Uri.fromFile(realFile).toString(), 5f))
        assertTrue(validateTimelineExportClips(validClips, context).isValid)

        val emptyRecord = ExportRecord("e1", 0L, "No File", SharePlatform.YOUTUBE, "1080p", "30fps", 5f, 1f, "")
        assertNull(resolveShareableExportUri(emptyRecord))
        assertNull(buildVideoShareIntent(emptyRecord))

        val contentUri = Uri.parse("content://media/external/video/media/42")
        val contentRecord = emptyRecord.copy(fileUri = contentUri.toString())
        val intent = buildVideoShareIntent(contentRecord)
        assertNotNull(intent)
        assertEquals(Intent.ACTION_SEND, intent?.action)
        assertEquals("video/mp4", intent?.type)
        assertEquals(contentUri, intent?.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        assertTrue(((intent?.flags ?: 0) and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
    }

    // --- Group D: Multi-scene Assembly & Honest QC Gate (M-EXP-05, M-EXP-13) ---

    @Test
    fun videoAssemblyEngine_preservesAllScenesAndBlocksMissingScene2() = runTest {
        val engine = VideoAssemblyEngine(context)
        val scene1File = File(tempDir, "s1.mp4").apply { writeBytes(ByteArray(2048) { 7 }) }
        val scene2File = File(tempDir, "s2.mp4").apply { writeBytes(ByteArray(2048) { 9 }) }
        val voice1File = File(tempDir, "v1.wav").apply { writeBytes(ByteArray(1024) { 3 }) }

        assertFalse(engine.validateMultiSceneProject(TextToVideoProject(scenes = emptyList())).isValid)

        val missingScene2 = TextToVideoProject(
            id = "p_missing",
            title = "Missing Two",
            scenes = listOf(
                TextToVideoScene(sceneNumber = 1, durationSeconds = 4f, visualDescription = "Scene 1 visual", narrationText = "One", generatedMediaUri = Uri.fromFile(scene1File).toString(), isVisualReady = true),
                TextToVideoScene(sceneNumber = 2, durationSeconds = 5f, visualDescription = "Scene 2 visual", narrationText = "Two", generatedMediaUri = "", isVisualReady = false)
            )
        )
        val failResult = engine.validateMultiSceneProject(missingScene2)
        assertFalse(failResult.isValid)
        assertEquals(listOf(2), failResult.missingSceneNumbers)

        val validTwoScenes = TextToVideoProject(
            id = "p_two",
            title = "Two Scenes",
            scenes = listOf(
                TextToVideoScene(sceneNumber = 2, durationSeconds = 5f, visualDescription = "Scene 2 visual", generatedMediaUri = Uri.fromFile(scene2File).toString(), isVisualReady = true, narrationText = "Second scene."),
                TextToVideoScene(sceneNumber = 1, durationSeconds = 4f, visualDescription = "Scene 1 visual", generatedMediaUri = Uri.fromFile(scene1File).toString(), generatedVoiceUri = Uri.fromFile(voice1File).toString(), isVisualReady = true, narrationText = "First scene.")
            )
        )
        val okResult = engine.validateMultiSceneProject(validTwoScenes)
        assertTrue(okResult.isValid)
        assertEquals(listOf(1, 2), okResult.scenes.map { it.sceneNumber })
        assertEquals(Uri.fromFile(voice1File).toString(), okResult.scenes.first().voiceUri)

        val assembled = engine.assembleVideoProject(validTwoScenes)
        assertEquals(2, assembled.cuts.size)
        assertEquals(9000L, assembled.videoDurationMs)
        assertEquals(0L, assembled.cuts[0].startMs)
        assertEquals(4000L, assembled.cuts[0].endMs)
        assertEquals(4000L, assembled.cuts[1].startMs)
        assertEquals(9000L, assembled.cuts[1].endMs)
    }

    @Test
    fun qualityCheckers_neverEmitFakePassForUnimplementedChecks() {
        val sceneFile = File(tempDir, "valid_scene.mp4").apply { writeBytes(ByteArray(2048) { 2 }) }
        val emptyReport = VideoQualityChecker(context).performFullQualityAudit(TextToVideoProject(scenes = emptyList()))
        assertFalse(emptyReport.isReadyForExport)
        assertTrue(emptyReport.errorCount >= 2)

        val project = TextToVideoProject(
            id = "qc_1",
            title = "QC Test",
            scenes = listOf(
                TextToVideoScene(
                    sceneNumber = 1,
                    durationSeconds = 5f,
                    visualDescription = "QC visual",
                    generatedMediaUri = Uri.fromFile(sceneFile).toString(),
                    isVisualReady = true,
                    narrationText = "Hello world"
                )
            )
        )
        val report = VideoQualityChecker(context).performFullQualityAudit(project)
        assertTrue(report.isReadyForExport)
        val mustNotBePass = setOf(
            "Black Frames",
            "Audio Clipping",
            "Loudness (LUFS)",
            "Caption Timing",
            "Safe Zones",
            "Aspect Ratio",
            "Frame Rate",
            "Resolution"
        )
        mustNotBePass.forEach { category ->
            val item = report.items.firstOrNull { it.category == category }
            assertNotNull("Missing audit item for $category", item)
            assertEquals("$category must be WARNING (not verified), not fake PASS", QualityStatus.WARNING, item?.status)
        }

        val finalCutReport = AIFinalCutReviewEngine.conductFinalCutReview(project)
        assertEquals(QualityStatus.WARNING, finalCutReport.items.first { it.category == "Transitions" }.status)
        assertEquals(QualityStatus.WARNING, finalCutReport.items.first { it.category == "Export Settings" }.status)

        val polishReport = TextToVideoEngine(context).auditVideoQuality(project)
        assertFalse(polishReport.captionSyncStatus.contains("100% Word-Accurate"))
        assertEquals(QualityStatus.WARNING, polishReport.items.first { it.category == "Audio Mastering" }.status)
    }
}
