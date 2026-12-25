package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.domain.db.DirectorNoteEntity
import com.example.domain.db.DirectorProjectEntity
import com.example.domain.db.EnvironmentProfileEntity
import com.example.domain.db.FinalCutOperationEntity
import com.example.domain.db.FinalCutReviewEntity
import com.example.domain.db.FinalCutVariantEntity
import com.example.domain.db.FinalProductionReportEntity
import com.example.domain.db.ProductionShotEntity
import com.example.domain.db.ProductionTakeEntity
import com.example.domain.db.ProjectSnapshotEntity
import com.example.domain.db.TextToVideoProjectEntity
import com.example.domain.db.VideoGenerationJobEntity
import com.example.domain.model.TextToVideoProject
import com.example.domain.model.TextToVideoScene
import com.example.domain.model.VisionCutProjectData
import com.example.domain.repository.ProjectSourceType
import com.example.domain.repository.RepositoryResult
import com.example.domain.repository.VisionCutRepository
import com.example.engine.MediaUriManager
import com.example.engine.ProjectFileManager
import com.google.gson.Gson
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class VisionCutRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: VisionCutRepository
    private val gson = Gson()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = AppDatabase.getDatabase(context)
        runBlocking(kotlinx.coroutines.Dispatchers.IO) {
            db.clearAllTables()
        }
        cleanStorage()
        repository = VisionCutRepository(context)
    }

    @After
    fun tearDown() {
        runBlocking(kotlinx.coroutines.Dispatchers.IO) {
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

        val demoFile = File(context.filesDir, "visioncut_demo_sample.mp4")
        if (demoFile.exists()) demoFile.delete()
    }

    private fun sampleVcp(
        id: String = "vcp_alpha_1",
        name: String = "Alpha Reel",
        videoUri: String = ""
    ) = VisionCutProjectData(
        id = id,
        name = name,
        createdTimeMs = 1_700_000_000_000L,
        lastModifiedMs = 1_700_000_001_000L,
        videoUri = videoUri,
        videoDurationMs = 12_000L,
        playheadPositionMs = 1_500L,
        speed = 1.0f
    )

    @Test
    fun `empty repository returns empty project list without auto seeding demo projects`() = runBlocking {
        val vcpRes = repository.listVcpProjects()
        assertTrue(vcpRes is RepositoryResult.Success)
        assertTrue((vcpRes as RepositoryResult.Success).data.isEmpty())

        val unifiedRes = repository.listAllProjects()
        assertTrue(unifiedRes is RepositoryResult.Success)
        assertTrue((unifiedRes as RepositoryResult.Success).data.isEmpty())

        // Auto-saved drafts remain excluded by default unless explicitly requested
        repository.saveProjectAutoDraft("Auto Draft", 5.0f, "[]")
        val withoutDrafts = repository.listAllProjects(includeAutoSavedDrafts = false) as RepositoryResult.Success
        val withDrafts = repository.listAllProjects(includeAutoSavedDrafts = true) as RepositoryResult.Success
        assertTrue(withoutDrafts.data.isEmpty())
        assertEquals(1, withDrafts.data.size)
        assertTrue(withDrafts.data.first().isAutoSavedDraft)
    }

    @Test
    fun `listAllProjects deduplicates shared IDs across vcp and Room and getProjectById resolves merged record`() = runBlocking {
        val saveRes = repository.saveVcpProject(sampleVcp(id = "shared_001", name = "Unified Cut"), syncToRoom = true)
        assertTrue(saveRes is RepositoryResult.Success)
        val savedVcp = (saveRes as RepositoryResult.Success).data

        val allRes = repository.listAllProjects() as RepositoryResult.Success
        assertEquals(1, allRes.data.size)
        val record = allRes.data.first()
        assertEquals("shared_001", record.id)
        assertEquals("Unified Cut", record.title)
        assertEquals(savedVcp.filePath, record.filePath)
        assertTrue(record.sources.contains(ProjectSourceType.VCP_FILE))
        assertTrue(record.sources.contains(ProjectSourceType.ROOM_PROJECT))

        val lookupRes = repository.getProjectById("shared_001") as RepositoryResult.Success
        assertNotNull(lookupRes.data)
        assertEquals("Unified Cut", lookupRes.data!!.title)

        val missingRes = repository.getProjectById("non_existent") as RepositoryResult.Success
        assertNull(missingRes.data)
    }

    @Test
    fun `renameProject synchronizes title across vcp file Room projects TTV projectJson and director projects`() = runBlocking {
        val sharedId = "sync_rename_42"
        val saveVcp = repository.saveVcpProject(sampleVcp(id = sharedId, name = "Initial Title"), syncToRoom = true)
        assertTrue(saveVcp is RepositoryResult.Success)
        val originalPath = (saveVcp as RepositoryResult.Success).data.filePath

        val ttvProj = TextToVideoProject(
            id = sharedId,
            title = "Initial Title",
            rawPrompt = "Prompt",
            scenes = listOf(TextToVideoScene(sceneNumber = 1, visualDescription = "Shot", narrationText = "Line"))
        )
        assertTrue(repository.saveTextToVideoProject(ttvProj) is RepositoryResult.Success)

        db.directorProjectDao().insertDirectorProject(
            DirectorProjectEntity(
                id = sharedId,
                title = "Initial Title",
                concept = "Concept",
                genre = "Sci-Fi",
                platformName = "YouTube",
                visualStyleName = "Cinematic",
                durationSeconds = 30,
                sceneCount = 1,
                fullPlanJson = "{}"
            )
        )

        val renameRes = repository.renameProject(sharedId, "Director Final Title")
        assertTrue(renameRes is RepositoryResult.Success)
        val renamedRecord = (renameRes as RepositoryResult.Success).data
        assertEquals("Director Final Title", renamedRecord.title)
        assertEquals(originalPath, renamedRecord.filePath)

        // Verify .vcp updated in-place (no duplicate file created)
        val vcpOnDisk = ProjectFileManager.findProjectFilesById(context, sharedId)
        assertEquals(1, vcpOnDisk.size)
        assertEquals("Director Final Title", ProjectFileManager.loadProjectFromFile(vcpOnDisk.first())?.name)

        // Verify Room tables & TTV JSON synchronized
        assertEquals("Director Final Title", db.projectDao().getProjectById(sharedId)?.title)
        val updatedTtvEntity = db.textToVideoDao().getProjectById(sharedId)
        assertNotNull(updatedTtvEntity)
        assertEquals("Director Final Title", updatedTtvEntity!!.title)
        val parsedTtv = gson.fromJson(updatedTtvEntity.projectJson, TextToVideoProject::class.java)
        assertEquals("Director Final Title", parsedTtv.title)
        assertEquals("Director Final Title", db.directorProjectDao().getDirectorProjectById(sharedId)?.title)

        // Blank rename rejected explicitly
        val blankRes = repository.renameProject(sharedId, "   ")
        assertTrue(blankRes is RepositoryResult.Error)
    }

    @Test
    fun `duplicateProject creates independent UUID file and thumbnail while preserving original`() = runBlocking {
        val originalSave = repository.saveVcpProject(sampleVcp(id = "orig_100", name = "Studio Cut"), syncToRoom = true)
        assertTrue(originalSave is RepositoryResult.Success)
        val original = (originalSave as RepositoryResult.Success).data

        val dupRes = repository.duplicateProject(original.id)
        assertTrue(dupRes is RepositoryResult.Success)
        val copy = (dupRes as RepositoryResult.Success).data

        assertNotEquals(original.id, copy.id)
        assertEquals("Studio Cut Copy", copy.title)
        assertNotEquals(original.filePath, copy.filePath)
        assertTrue(File(copy.filePath).exists())
        assertTrue(File(original.filePath).exists())

        val allProjects = (repository.listAllProjects() as RepositoryResult.Success).data
        assertEquals(2, allProjects.size)

        // Also duplicate a TTV-only project cleanly
        val ttvOnly = TextToVideoProject(
            id = "ttv_only_1",
            title = "Story Idea",
            rawPrompt = "Prompt",
            scenes = listOf(TextToVideoScene(sceneNumber = 1, visualDescription = "Desc", narrationText = "Nar"))
        )
        repository.saveTextToVideoProject(ttvOnly)
        val dupTtvRes = repository.duplicateProject("ttv_only_1")
        assertTrue(dupTtvRes is RepositoryResult.Success)
        val dupTtvRecord = (dupTtvRes as RepositoryResult.Success).data
        assertNotEquals("ttv_only_1", dupTtvRecord.id)
        assertEquals("Story Idea Copy", dupTtvRecord.title)
        val dupTtvParsed = (repository.getTextToVideoProjectById(dupTtvRecord.id) as RepositoryResult.Success).data
        assertNotNull(dupTtvParsed)
        assertEquals(dupTtvRecord.id, dupTtvParsed!!.id)
        assertEquals("Story Idea Copy", dupTtvParsed.title)
    }

    @Test
    fun `deleteProject cleans child records TTV cache and protects shared copied media and demo video`() = runBlocking {
        val copiedMediaDir = File(context.filesDir, "${MediaUriManager.APP_MEDIA_DIR_NAME}/imported").apply { mkdirs() }
        val sharedCopiedFile = File(copiedMediaDir, "shared_clip.mp4").apply { writeText("shared_video_bytes") }
        val exclusiveCopiedFile = File(copiedMediaDir, "exclusive_a.mp4").apply { writeText("exclusive_video_bytes") }
        val demoSampleFile = File(context.filesDir, "visioncut_demo_sample.mp4").apply { writeText("demo_bytes") }

        val sharedUri = Uri.fromFile(sharedCopiedFile).toString()
        val exclusiveUri = Uri.fromFile(exclusiveCopiedFile).toString()
        val demoUri = Uri.fromFile(demoSampleFile).toString()

        val projA = sampleVcp(id = "del_a", name = "Project A", videoUri = sharedUri)
            .copy(musicUri = exclusiveUri, bgRemover = com.example.domain.model.ProjectBgRemoverConfig(replaceBgUri = demoUri))
        val projB = sampleVcp(id = "del_b", name = "Project B", videoUri = sharedUri)

        assertTrue(repository.saveVcpProject(projA, syncToRoom = true) is RepositoryResult.Success)
        assertTrue(repository.saveVcpProject(projB, syncToRoom = true) is RepositoryResult.Success)

        // Seed child records & TTV cache for Project A
        val ttvCacheDir = File(context.filesDir, "ttv_cache/del_a").apply { mkdirs() }
        val ttvCacheFile = File(ttvCacheDir, "scene_1.png").apply { writeText("png") }
        assertTrue(ttvCacheFile.exists())

        db.videoGenerationJobDao().insertOrUpdateJob(
            VideoGenerationJobEntity("job_1", "Mock", "s1", "del_a", "sess_1", status = "COMPLETED")
        )
        db.projectSnapshotDao().insertSnapshot(
            ProjectSnapshotEntity("snap_1", "del_a", "v1", "desc", stateJson = "{}")
        )
        db.productionShotDao().insertShot(
            ProductionShotEntity(
                shotId = "shot_1", projectId = "del_a", sceneId = "scene_1",
                sceneNumber = 1, shotNumber = 1, shotType = "WIDE", cameraMovement = "STATIC",
                lens = "35mm", aperture = "f/2.8", durationSeconds = 4f,
                visualPrompt = "p", negativePrompt = "n", characterIdsJson = "[]",
                environmentProfileId = "env_1", styleProfileId = "style_1", audioCue = "c",
                beatMarkerMs = 0L, status = "READY", takeCount = 1, approvedTakeId = "take_1"
            )
        )
        db.productionTakeDao().insertTake(
            ProductionTakeEntity(
                takeId = "take_1", shotId = "shot_1", takeLabel = "T1", provider = "Mock",
                model = "v1", mediaUri = "", mediaSourceType = "AI_IMAGE_MOTION",
                durationSeconds = 4f, resolution = "1080p", codec = "H264",
                generationStatus = "COMPLETED", validationStatus = "VALID",
                directorScore = 9, reviewStatus = "APPROVED", reviewNotes = ""
            )
        )
        db.environmentProfileDao().insertProfile(
            EnvironmentProfileEntity("env_1", "scene_1", "Lab", "Modern", "Clear", "Night", "Rim", "#000", "Monitors", "Moody", "35mm")
        )
        db.directorNoteDao().insertNote(DirectorNoteEntity("note_1", "PROJECT", "del_a", "Keep lighting", true))
        db.finalCutReviewDao().insertReview(
            FinalCutReviewEntity("rev_1", "del_a", "PASS", 95, "MEDIA_ANALYSIS", 0, "[]", "ok", "ok", "ok", "ok", "ok", "ok")
        )
        db.finalCutVariantDao().insertVariant(
            FinalCutVariantEntity("var_1", "del_a", "DIRECTOR", "Cut", "Desc", 10f, "", "[]", "[]", "[]", "[]", "[]", "YouTube")
        )
        db.finalCutOperationDao().insertOperation(FinalCutOperationEntity("op_1", "del_a", "TRIM", "VIDEO", "clip_1", "{}"))
        db.finalProductionReportDao().insertReport(
            FinalProductionReportEntity("rep_1", "del_a", "Project A", 1, 1, 1, 0, 4f, "OK", "OK", "OK", "OK", "READY_FOR_EXPORT", "[]", "[]", "snap_1")
        )

        // Delete Project A
        val delARes = repository.deleteProject("del_a")
        assertTrue(delARes is RepositoryResult.Success)

        // Child rows and TTV cache must all be cleaned up
        assertNull(db.projectDao().getProjectById("del_a"))
        assertTrue(db.videoGenerationJobDao().getJobsForProject("del_a").first().isEmpty())
        assertTrue(db.projectSnapshotDao().getSnapshotsForProject("del_a").first().isEmpty())
        assertNull(db.productionShotDao().getShotById("shot_1"))
        assertNull(db.productionTakeDao().getTakeById("take_1"))
        assertNull(db.environmentProfileDao().getProfileForScene("scene_1"))
        assertTrue(db.directorNoteDao().getNotesForTarget("PROJECT", "del_a").first().isEmpty())
        assertNull(db.finalCutReviewDao().getLatestReviewForProject("del_a"))
        assertTrue(db.finalCutVariantDao().getVariantsForProject("del_a").first().isEmpty())
        assertTrue(db.finalCutOperationDao().getOperationsForProject("del_a").first().isEmpty())
        assertNull(db.finalProductionReportDao().getLatestReportForProject("del_a"))
        assertFalse(ttvCacheFile.exists())

        // Exclusive copied media deleted; shared copied media & demo sample preserved
        assertFalse("Exclusive copied media should be deleted", exclusiveCopiedFile.exists())
        assertTrue("Shared copied media referenced by Project B MUST be preserved", sharedCopiedFile.exists())
        assertTrue("Demo sample asset MUST never be deleted", demoSampleFile.exists())

        // Now delete Project B -> zero remaining projects reference shared_clip.mp4, so it gets cleaned up
        val delBRes = repository.deleteProject("del_b")
        assertTrue(delBRes is RepositoryResult.Success)
        assertFalse("Shared copied media should now be deleted after last project removed", sharedCopiedFile.exists())
        assertTrue("Demo sample asset MUST still never be deleted", demoSampleFile.exists())
    }

    @Test
    fun `getLatestRecoverableTextToVideoProject reads real text_to_video_projects and ignores vcp or corrupt rows`() = runBlocking {
        // Save a regular .vcp editor project - must NEVER leak into TTV recovery
        repository.saveVcpProject(sampleVcp(id = "vcp_editor_only", name = "Editor Project", videoUri = "content://media/1"))

        // Insert a corrupt row in text_to_video_projects
        db.textToVideoDao().insertProject(
            TextToVideoProjectEntity(
                id = "ttv_corrupt",
                title = "Corrupt",
                rawPrompt = "Broken",
                categoryName = "CINEMATIC",
                visualStyleName = "CINEMATIC",
                aspectRatioName = "PORTRAIT_9_16",
                statusName = "DRAFT",
                sceneCount = 1,
                projectJson = "{broken-json",
                lastModifiedMs = 2_000_000_000_000L
            )
        )

        // Insert a valid TTV project with 2 scenes
        val validTtv = TextToVideoProject(
            id = "ttv_recoverable",
            title = "Recovered AI Film",
            rawPrompt = "Space odyssey",
            scenes = listOf(
                TextToVideoScene(sceneNumber = 1, visualDescription = "Launch", narrationText = "Liftoff"),
                TextToVideoScene(sceneNumber = 2, visualDescription = "Orbit", narrationText = "Stars")
            )
        )
        assertTrue(repository.saveTextToVideoProject(validTtv) is RepositoryResult.Success)

        val recoveryRes = repository.getLatestRecoverableTextToVideoProject(excludeProjectId = "active_new_session")
        assertTrue(recoveryRes is RepositoryResult.Success)
        val recovered = (recoveryRes as RepositoryResult.Success).data
        assertNotNull(recovered)
        assertEquals("ttv_recoverable", recovered!!.id)
        assertEquals("Recovered AI Film", recovered.title)
        assertEquals(2, recovered.scenes.size)

        // Excluding itself returns null instead of inventing a project from vcp_editor_only
        val excludedRes = repository.getLatestRecoverableTextToVideoProject(excludeProjectId = "ttv_recoverable")
        assertTrue(excludedRes is RepositoryResult.Success)
        assertNull((excludedRes as RepositoryResult.Success).data)
    }

    @Test
    fun `missing and blank IDs return explicit error results instead of silently succeeding`() = runBlocking {
        assertTrue(repository.getProjectById("") is RepositoryResult.Error)
        assertTrue(repository.renameProject("missing", "Name") is RepositoryResult.Error)
        assertTrue(repository.duplicateProject("missing") is RepositoryResult.Error)
        assertTrue(repository.deleteProject("missing") is RepositoryResult.Error)
        assertTrue(repository.shareProject("missing") is RepositoryResult.Error)

        // Room-only project without .vcp file cannot be shared as .vcp
        repository.saveUserProject("room_only_1", "Room Only", 10f, "[]")
        assertTrue(repository.shareProject("room_only_1") is RepositoryResult.Error)
    }
}
