package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkInfo
import com.example.domain.db.AppDatabase
import com.example.domain.db.TextToVideoProjectEntity
import com.example.domain.db.VideoGenerationJobEntity
import com.example.domain.model.CameraDirectionType
import com.example.domain.model.JobStatus
import com.example.domain.model.MediaSourceType
import com.example.domain.model.TextToVideoProject
import com.example.domain.model.TextToVideoScene
import com.example.domain.model.VideoGenerationRequest
import com.example.domain.repository.RepositoryResult
import com.example.domain.repository.VisionCutRepository
import com.example.engine.GenerationJobMetadataStore
import com.example.engine.GenerationJobScheduler
import com.example.engine.GenerationSubmissionPhase
import com.example.engine.RealVideoGenerationProvider
import com.example.engine.RemoteOperationPollResult
import com.example.engine.SceneAsset
import com.example.engine.TextToVideoAssetCache
import com.example.engine.VideoAssetValidator
import com.example.engine.VideoGenerationJobMetadata
import com.example.engine.VideoGenerationJobProcessor
import com.example.engine.VideoProviderException
import com.example.engine.WorkManagerClient
import com.example.ui.screens.GenerationQueueScreen
import com.example.ui.theme.VisionCutTheme
import com.google.gson.Gson
import com.sun.net.httpserver.HttpServer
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
import java.io.IOException
import java.net.InetSocketAddress
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class Phase19Step6DTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var metadataStore: GenerationJobMetadataStore
    private lateinit var assetCache: TextToVideoAssetCache
    private lateinit var fakeWorkClient: FakeWorkManagerClient
    private val gson = Gson()

    private data class EnqueuedCall(
        val uniqueWorkName: String,
        val policy: ExistingWorkPolicy,
        val request: OneTimeWorkRequest
    )

    private class FakeWorkManagerClient(
        private val onEnqueueHook: ((String, ExistingWorkPolicy, OneTimeWorkRequest) -> Unit)? = null
    ) : WorkManagerClient {
        val enqueued = mutableListOf<EnqueuedCall>()
        val cancelledUniqueWork = mutableListOf<String>()
        val cancelledTags = mutableListOf<String>()
        val states = mutableMapOf<String, WorkInfo.State>()
        var throwOnEnqueue: Throwable? = null

        override fun enqueueUniqueWork(
            uniqueWorkName: String,
            existingWorkPolicy: ExistingWorkPolicy,
            workRequest: OneTimeWorkRequest
        ) {
            throwOnEnqueue?.let { throw it }
            onEnqueueHook?.invoke(uniqueWorkName, existingWorkPolicy, workRequest)
            enqueued.add(EnqueuedCall(uniqueWorkName, existingWorkPolicy, workRequest))
            states[uniqueWorkName] = WorkInfo.State.ENQUEUED
        }

        override fun cancelUniqueWork(uniqueWorkName: String) {
            cancelledUniqueWork.add(uniqueWorkName)
            states[uniqueWorkName] = WorkInfo.State.CANCELLED
        }

        override fun cancelAllWorkByTag(tag: String) {
            cancelledTags.add(tag)
        }

        override fun getWorkInfoStateForUniqueWork(uniqueWorkName: String): WorkInfo.State? {
            return states[uniqueWorkName]
        }
    }

    private class FakeVideoProvider(
        context: Context,
        var configured: Boolean = true,
        var submitHandler: suspend (VideoGenerationRequest, String?) -> Result<String> = { _, _ -> Result.success("operations/test_op_1") },
        var pollHandler: suspend (String) -> RemoteOperationPollResult = { RemoteOperationPollResult.Completed("https://example.test/video.mp4") },
        var downloadHandler: suspend (String, File) -> Result<File> = { _, file ->
            file.parentFile?.mkdirs()
            file.writeBytes(ByteArray(2048) { 0x11 })
            Result.success(file)
        }
    ) : RealVideoGenerationProvider(context, apiKeyProviderOverride = { if (configured) "test-key" else null }) {
        val submitCalls = AtomicInteger(0)
        val pollCalls = AtomicInteger(0)
        val downloadCalls = AtomicInteger(0)

        override fun isConfigured(): Boolean = configured

        override suspend fun submitLongRunningOperation(
            request: VideoGenerationRequest,
            idempotencyKey: String?
        ): Result<String> {
            submitCalls.incrementAndGet()
            return submitHandler(request, idempotencyKey)
        }

        override suspend fun pollOperation(operationName: String): RemoteOperationPollResult {
            pollCalls.incrementAndGet()
            return pollHandler(operationName)
        }

        override suspend fun downloadFromUrl(videoUrl: String, targetFile: File): Result<File> {
            downloadCalls.incrementAndGet()
            return downloadHandler(videoUrl, targetFile)
        }
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = AppDatabase.getDatabase(context)
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
        File(context.filesDir, "ttv_cache").deleteRecursively()
        metadataStore = GenerationJobMetadataStore(context)
        assetCache = TextToVideoAssetCache(context)
        fakeWorkClient = FakeWorkManagerClient()
    }

    @After
    fun tearDown() {
        runBlocking(Dispatchers.IO) {
            db.clearAllTables()
        }
        File(context.filesDir, "ttv_cache").deleteRecursively()
    }

    private fun sampleScene(id: String = "scene_1", desc: String = "Aerial shot of neon harbor") =
        TextToVideoScene(
            id = id,
            sceneNumber = 1,
            visualDescription = desc,
            narrationText = "Night settles over the docks.",
            durationSeconds = 5.0f,
            cameraDirection = CameraDirectionType.DRONE_SHOT
        )

    private suspend fun insertTtvProject(projectId: String, sceneId: String = "scene_1"): TextToVideoProject {
        val project = TextToVideoProject(
            id = projectId,
            title = "Harbor Film",
            rawPrompt = "Neon harbor story",
            scenes = listOf(sampleScene(id = sceneId))
        )
        db.textToVideoDao().insertProject(
            TextToVideoProjectEntity(
                id = project.id,
                title = project.title,
                rawPrompt = project.rawPrompt,
                categoryName = project.promptCategory.name,
                visualStyleName = project.visualStyle.name,
                aspectRatioName = project.aspectRatio.name,
                statusName = project.status.name,
                sceneCount = project.scenes.size,
                projectJson = gson.toJson(project),
                lastModifiedMs = project.updatedAt
            )
        )
        return project
    }

    @Test
    fun `enqueue persists QUEUED job and metadata BEFORE WorkManager enqueue with constraints backoff and dedup`() = runBlocking {
        var dbStatusAtEnqueue: String? = null
        var metaExistsAtEnqueue = false
        val inspectingClient = FakeWorkManagerClient(
            onEnqueueHook = { uniqueName, _, _ ->
                val jobId = uniqueName.removePrefix("visioncut_gen_job_")
                dbStatusAtEnqueue = runBlocking { db.videoGenerationJobDao().getJobById(jobId)?.status }
                metaExistsAtEnqueue = metadataStore.load(jobId) != null
            }
        )
        val scheduler = GenerationJobScheduler(context, db, metadataStore, inspectingClient, assetCache)
        val scene = sampleScene()

        val firstRes = scheduler.enqueueSceneGeneration("proj_q1", scene, "Cinematic", "16:9")
        assertTrue(firstRes.isSuccess)
        val jobId = firstRes.getOrThrow()

        assertEquals("Room row must be QUEUED BEFORE enqueueUniqueWork", JobStatus.QUEUED.name, dbStatusAtEnqueue)
        assertTrue("Sidecar metadata must exist BEFORE enqueueUniqueWork", metaExistsAtEnqueue)
        assertEquals(1, inspectingClient.enqueued.size)

        val call = inspectingClient.enqueued.first()
        assertEquals(GenerationJobScheduler.uniqueWorkName(jobId), call.uniqueWorkName)
        assertEquals(ExistingWorkPolicy.KEEP, call.policy)
        assertEquals(NetworkType.CONNECTED, call.request.workSpec.constraints.requiredNetworkType)
        assertEquals(BackoffPolicy.EXPONENTIAL, call.request.workSpec.backoffPolicy)
        assertEquals(
            TimeUnit.SECONDS.toMillis(GenerationJobScheduler.INITIAL_BACKOFF_SECONDS),
            call.request.workSpec.backoffDelayDuration
        )
        assertTrue(call.request.tags.contains(GenerationJobScheduler.TAG_ALL_GENERATION_JOBS))
        assertTrue(call.request.tags.contains(GenerationJobScheduler.jobTag(jobId)))
        assertTrue(call.request.tags.contains(GenerationJobScheduler.projectTag("proj_q1")))

        // Duplicate enqueue for same active (projectId, sceneId) reuses existing job without second enqueue
        val secondRes = scheduler.enqueueSceneGeneration("proj_q1", scene, "Cinematic", "16:9")
        assertTrue(secondRes.isSuccess)
        assertEquals(jobId, secondRes.getOrThrow())
        assertEquals("Duplicate scheduling must NOT enqueue a second WorkRequest", 1, inspectingClient.enqueued.size)
    }

    @Test
    fun `partial write safeguards roll back sidecar on Room failure and mark FAILED on enqueue failure`() = runBlocking {
        val failingMetaStore = object : GenerationJobMetadataStore(context) {
            override fun save(metadata: VideoGenerationJobMetadata): Result<Unit> =
                Result.failure(IOException("Disk quota exceeded"))
        }
        val metaFailScheduler = GenerationJobScheduler(context, db, failingMetaStore, fakeWorkClient, assetCache)
        val metaFailRes = metaFailScheduler.enqueueSceneGeneration("proj_pf", sampleScene(), "Cinematic", "16:9")
        assertTrue(metaFailRes.isFailure)
        assertTrue(db.videoGenerationJobDao().getAllJobsOnce().isEmpty())
        assertTrue(fakeWorkClient.enqueued.isEmpty())

        // Now let persistence succeed, fail WorkManager enqueue -> persisted row must NOT stay stuck in QUEUED
        fakeWorkClient.throwOnEnqueue = IllegalStateException("WorkManager unavailable")
        val enqueueFailScheduler = GenerationJobScheduler(context, db, metadataStore, fakeWorkClient, assetCache)
        val enqRes = enqueueFailScheduler.enqueueSceneGeneration("proj_enq_fail", sampleScene(), "Cinematic", "16:9")
        assertTrue(enqRes.isFailure)

        val jobs = db.videoGenerationJobDao().getAllJobsOnce()
        assertEquals(1, jobs.size)
        assertEquals(JobStatus.FAILED.name, jobs.first().status)
        assertEquals("ENQUEUE_FAILED", jobs.first().errorCode)
    }

    @Test
    fun `transient HTTP failure retries without prematurely marking job FAILED then fails once exhausted`() = runBlocking {
        val scheduler = GenerationJobScheduler(context, db, metadataStore, fakeWorkClient, assetCache)
        val jobId = scheduler.enqueueSceneGeneration("proj_retry", sampleScene(), "Cinematic", "16:9").getOrThrow()

        val provider = FakeVideoProvider(
            context = context,
            submitHandler = { _, _ ->
                Result.failure(VideoProviderException("Rate limit", "HTTP_RATE_LIMIT", httpCode = 429, isRetryable = true))
            }
        )
        val processor = VideoGenerationJobProcessor(context, db, metadataStore, provider, assetCache, pollDelayMs = 0L)
        val baseInput = VideoGenerationJobProcessor.ExecutionInput(
            jobId = jobId,
            projectId = "proj_retry",
            sceneId = "scene_1",
            prompt = "Aerial shot of neon harbor",
            style = "Cinematic",
            aspectRatio = "16:9",
            durationSeconds = 5.0f,
            cameraMotion = "Drone Orbit",
            runAttemptCount = 0
        )

        // Attempt 0 -> Retry, MUST NOT be marked FAILED yet
        val retryOutcome = processor.execute(baseInput)
        assertTrue(retryOutcome is VideoGenerationJobProcessor.Outcome.Retry)
        val afterAttempt0 = db.videoGenerationJobDao().getJobById(jobId)!!
        assertFalse("Retry must NOT prematurely mark job FAILED", afterAttempt0.status == JobStatus.FAILED.name)
        assertEquals(1, afterAttempt0.retryCount)
        assertTrue(afterAttempt0.errorMessage.orEmpty().contains("Retry pending"))

        // Attempt 3 (exhausted) -> Permanent FAILED
        val exhaustedOutcome = processor.execute(baseInput.copy(runAttemptCount = VideoGenerationJobProcessor.MAX_RETRY_ATTEMPTS))
        assertTrue(exhaustedOutcome is VideoGenerationJobProcessor.Outcome.Failure)
        val afterExhausted = db.videoGenerationJobDao().getJobById(jobId)!!
        assertEquals(JobStatus.FAILED.name, afterExhausted.status)
        assertEquals("HTTP_RATE_LIMIT", afterExhausted.errorCode)
    }

    @Test
    fun `permanent failure from unconfigured key HTTP 403 or corrupt asset marks FAILED immediately`() = runBlocking {
        val scheduler = GenerationJobScheduler(context, db, metadataStore, fakeWorkClient, assetCache)

        // 1. Unconfigured provider
        val jobUnconf = scheduler.enqueueSceneGeneration("proj_p1", sampleScene("s_unconf"), "Cinematic", "16:9").getOrThrow()
        val unconfProc = VideoGenerationJobProcessor(context, db, metadataStore, FakeVideoProvider(context, configured = false), assetCache, pollDelayMs = 0L)
        val unconfRes = unconfProc.execute(VideoGenerationJobProcessor.ExecutionInput(jobUnconf, "proj_p1", "s_unconf", "Prompt", "Cinematic", "16:9", 4f, "Dolly In", 0))
        assertTrue(unconfRes is VideoGenerationJobProcessor.Outcome.Failure)
        assertEquals("PROVIDER_NOT_CONFIGURED", db.videoGenerationJobDao().getJobById(jobUnconf)!!.errorCode)

        // 2. Corrupt downloaded asset
        val jobCorrupt = scheduler.enqueueSceneGeneration("proj_p2", sampleScene("s_corrupt"), "Cinematic", "16:9").getOrThrow()
        val corruptProc = VideoGenerationJobProcessor(
            context = context,
            database = db,
            metadataStore = metadataStore,
            provider = FakeVideoProvider(context),
            assetCache = assetCache,
            pollDelayMs = 0L,
            assetValidator = { VideoAssetValidator.ValidationResult(isValid = false, errorMessage = "Invalid MP4 header") }
        )
        val corruptRes = corruptProc.execute(VideoGenerationJobProcessor.ExecutionInput(jobCorrupt, "proj_p2", "s_corrupt", "Prompt", "Cinematic", "16:9", 4f, "Dolly In", 0))
        assertTrue(corruptRes is VideoGenerationJobProcessor.Outcome.Failure)
        assertEquals(JobStatus.FAILED.name, db.videoGenerationJobDao().getJobById(jobCorrupt)!!.status)
        assertEquals("CORRUPT_ASSET", db.videoGenerationJobDao().getJobById(jobCorrupt)!!.errorCode)
    }

    @Test
    fun `persisted remoteOperationName and remoteDownloadUrl prevent duplicate submissions and crash window halts safely`() = runBlocking {
        val scheduler = GenerationJobScheduler(context, db, metadataStore, fakeWorkClient, assetCache)

        // Case A: Resuming with persisted operationName skips submit completely
        val jobOp = scheduler.enqueueSceneGeneration("proj_dup", sampleScene("s_op"), "Cinematic", "16:9").getOrThrow()
        val opMeta = metadataStore.load(jobOp)!!.copy(
            submissionPhase = GenerationSubmissionPhase.REMOTE_OPERATION_ACCEPTED,
            remoteOperationName = "operations/persisted_abc"
        )
        metadataStore.save(opMeta)
        db.videoGenerationJobDao().updateJobRemoteHandle(jobOp, JobStatus.PROCESSING.name, 0.15f, "operations/persisted_abc")

        val opProvider = FakeVideoProvider(context)
        val opProc = VideoGenerationJobProcessor(
            context, db, metadataStore, opProvider, assetCache, pollDelayMs = 0L,
            assetValidator = { VideoAssetValidator.ValidationResult(isValid = true, durationMs = 5000L, width = 1920, height = 1080) }
        )
        val opRes = opProc.execute(VideoGenerationJobProcessor.ExecutionInput(jobOp, "proj_dup", "s_op", "Prompt", "Cinematic", "16:9", 5f, "Dolly In", 1))
        assertTrue(opRes is VideoGenerationJobProcessor.Outcome.Success)
        assertEquals("Must NOT re-submit when operationName is already persisted", 0, opProvider.submitCalls.get())
        assertEquals(1, opProvider.pollCalls.get())
        assertEquals(1, opProvider.downloadCalls.get())

        // Case B: Resuming with persisted downloadUrl skips submit AND poll
        val jobDl = scheduler.enqueueSceneGeneration("proj_dup", sampleScene("s_dl"), "Cinematic", "16:9").getOrThrow()
        val dlMeta = metadataStore.load(jobDl)!!.copy(
            submissionPhase = GenerationSubmissionPhase.DOWNLOAD_READY,
            remoteOperationName = "operations/persisted_xyz",
            remoteDownloadUrl = "https://example.test/final.mp4"
        )
        metadataStore.save(dlMeta)
        db.videoGenerationJobDao().updateJobRemoteHandle(jobDl, JobStatus.DOWNLOADING.name, 0.85f, "https://example.test/final.mp4")

        val dlProvider = FakeVideoProvider(context)
        val dlProc = VideoGenerationJobProcessor(
            context, db, metadataStore, dlProvider, assetCache, pollDelayMs = 0L,
            assetValidator = { VideoAssetValidator.ValidationResult(isValid = true, durationMs = 5000L, width = 1920, height = 1080) }
        )
        val dlRes = dlProc.execute(VideoGenerationJobProcessor.ExecutionInput(jobDl, "proj_dup", "s_dl", "Prompt", "Cinematic", "16:9", 5f, "Dolly In", 1))
        assertTrue(dlRes is VideoGenerationJobProcessor.Outcome.Success)
        assertEquals(0, dlProvider.submitCalls.get())
        assertEquals(0, dlProvider.pollCalls.get())
        assertEquals(1, dlProvider.downloadCalls.get())

        // Case C: Crash window (SUBMISSION_IN_FLIGHT with no handle) halts WITHOUT auto-resubmitting
        val jobCrash = scheduler.enqueueSceneGeneration("proj_dup", sampleScene("s_crash"), "Cinematic", "16:9").getOrThrow()
        val crashMeta = metadataStore.load(jobCrash)!!.copy(
            submissionPhase = GenerationSubmissionPhase.SUBMISSION_IN_FLIGHT,
            remoteOperationName = null,
            remoteDownloadUrl = null
        )
        metadataStore.save(crashMeta)
        val crashProvider = FakeVideoProvider(context)
        val crashProc = VideoGenerationJobProcessor(context, db, metadataStore, crashProvider, assetCache, pollDelayMs = 0L)
        val crashRes = crashProc.execute(VideoGenerationJobProcessor.ExecutionInput(jobCrash, "proj_dup", "s_crash", "Prompt", "Cinematic", "16:9", 5f, "Dolly In", 1))
        assertTrue(crashRes is VideoGenerationJobProcessor.Outcome.Failure)
        assertEquals("Must NOT blindly re-submit during unknown submission crash window", 0, crashProvider.submitCalls.get())
        assertEquals(
            GenerationJobScheduler.ERROR_CODE_SUBMISSION_OUTCOME_UNKNOWN,
            db.videoGenerationJobDao().getJobById(jobCrash)!!.errorCode
        )
    }

    @Test
    fun `RealVideoGenerationProvider rejects omitted operation name and classifies HTTP errors accurately`() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val mode = AtomicInteger(0)
        server.createContext("/models/veo-2.0-generate-001:predictLongRunning") { exchange ->
            val (code, body) = when (mode.get()) {
                0 -> 200 to "{}" // Missing 'name' field — must NOT fabricate fake operation ID!
                1 -> 403 to """{"error":{"message":"Forbidden"}}"""
                2 -> 429 to """{"error":{"message":"Quota exceeded"}}"""
                else -> 200 to """{"name":"operations/real_server_op_77"}"""
            }
            val bytes = body.toByteArray(Charsets.UTF_8)
            exchange.sendResponseHeaders(code, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            val baseUrl = "http://127.0.0.1:${server.address.port}"
            val provider = RealVideoGenerationProvider(
                context = context,
                baseUrlOverride = baseUrl,
                apiKeyProviderOverride = { "dummy-test-key" }
            )
            val req = VideoGenerationRequest(prompt = "Ocean cliffs at dawn")

            // 1. Missing 'name' -> explicit non-retryable failure (no fake UUID op)
            mode.set(0)
            val missingName = provider.submitLongRunningOperation(req)
            assertTrue(missingName.isFailure)
            val missingErr = missingName.exceptionOrNull() as VideoProviderException
            assertEquals("INVALID_PROVIDER_RESPONSE", missingErr.errorCode)
            assertFalse(missingErr.isRetryable)

            // 2. HTTP 403 -> permanent
            mode.set(1)
            val forbidden = provider.submitLongRunningOperation(req)
            assertTrue(forbidden.isFailure)
            assertFalse((forbidden.exceptionOrNull() as VideoProviderException).isRetryable)

            // 3. HTTP 429 -> transient retryable
            mode.set(2)
            val rateLimit = provider.submitLongRunningOperation(req)
            assertTrue(rateLimit.isFailure)
            assertTrue((rateLimit.exceptionOrNull() as VideoProviderException).isRetryable)

            // 4. Valid real response -> exact operation name returned
            mode.set(3)
            val ok = provider.submitLongRunningOperation(req)
            assertTrue(ok.isSuccess)
            assertEquals("operations/real_server_op_77", ok.getOrThrow())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `transactional completion updates both job and scene and rolls back on corrupt project JSON`() = runBlocking {
        // 1. Happy path transactional commit
        insertTtvProject("proj_tx_ok", "scene_tx_1")
        val scheduler = GenerationJobScheduler(context, db, metadataStore, fakeWorkClient, assetCache)
        val okJobId = scheduler.enqueueSceneGeneration("proj_tx_ok", sampleScene("scene_tx_1"), "Cinematic", "16:9").getOrThrow()

        val okProc = VideoGenerationJobProcessor(
            context, db, metadataStore, FakeVideoProvider(context), assetCache, pollDelayMs = 0L,
            assetValidator = { VideoAssetValidator.ValidationResult(isValid = true, durationMs = 5000L, width = 1920, height = 1080) }
        )
        val okOutcome = okProc.execute(VideoGenerationJobProcessor.ExecutionInput(okJobId, "proj_tx_ok", "scene_tx_1", "Prompt", "Cinematic", "16:9", 5f, "Dolly In", 0))
        assertTrue(okOutcome is VideoGenerationJobProcessor.Outcome.Success)

        val savedJob = db.videoGenerationJobDao().getJobById(okJobId)!!
        assertEquals(JobStatus.COMPLETED.name, savedJob.status)
        assertEquals(1.0f, savedJob.progress, 0.001f)
        val updatedProject = gson.fromJson(db.textToVideoDao().getProjectById("proj_tx_ok")!!.projectJson, TextToVideoProject::class.java)
        val updatedScene = updatedProject.scenes.first { it.id == "scene_tx_1" }
        assertTrue(updatedScene.isVisualReady)
        assertEquals(MediaSourceType.REAL_AI_VIDEO, updatedScene.mediaSourceType)
        assertEquals(savedJob.localAssetPath, updatedScene.generatedMediaUri)

        // 2. Corrupt project JSON -> transaction MUST roll back so job is NOT falsely COMPLETED
        db.textToVideoDao().insertProject(
            TextToVideoProjectEntity(
                id = "proj_tx_bad",
                title = "Broken",
                rawPrompt = "Broken",
                categoryName = "STORY",
                visualStyleName = "CINEMATIC",
                aspectRatioName = "PORTRAIT_9_16",
                statusName = "DRAFT",
                sceneCount = 1,
                projectJson = "{broken-json",
                lastModifiedMs = 1L
            )
        )
        val badJobId = scheduler.enqueueSceneGeneration("proj_tx_bad", sampleScene("scene_tx_2"), "Cinematic", "16:9").getOrThrow()
        val badProc = VideoGenerationJobProcessor(
            context, db, metadataStore, FakeVideoProvider(context), assetCache, pollDelayMs = 0L,
            assetValidator = { VideoAssetValidator.ValidationResult(isValid = true, durationMs = 5000L, width = 1920, height = 1080) }
        )
        val badOutcome = badProc.execute(VideoGenerationJobProcessor.ExecutionInput(badJobId, "proj_tx_bad", "scene_tx_2", "Prompt", "Cinematic", "16:9", 5f, "Dolly In", 0))
        assertTrue(badOutcome is VideoGenerationJobProcessor.Outcome.Failure)
        assertEquals("Job must NOT be COMPLETED when parent project update rolls back", JobStatus.FAILED.name, db.videoGenerationJobDao().getJobById(badJobId)!!.status)
    }

    @Test
    fun `project deletion while worker is active aborts cleanly and cleans up sidecars`() = runBlocking {
        insertTtvProject("proj_del_active", "scene_del")
        val scheduler = GenerationJobScheduler(context, db, metadataStore, fakeWorkClient, assetCache)
        val jobId = scheduler.enqueueSceneGeneration("proj_del_active", sampleScene("scene_del"), "Cinematic", "16:9").getOrThrow()

        // Sibling project sidecar must stay untouched
        insertTtvProject("proj_keep", "scene_keep")
        val siblingJobId = scheduler.enqueueSceneGeneration("proj_keep", sampleScene("scene_keep"), "Cinematic", "16:9").getOrThrow()

        // Provider deletes the project while worker is mid-download
        val repo = VisionCutRepository(context)
        val midFlightProvider = FakeVideoProvider(
            context = context,
            downloadHandler = { _, file ->
                repo.deleteProject("proj_del_active")
                file.parentFile?.mkdirs()
                file.writeBytes(ByteArray(2048) { 0x22 })
                Result.success(file)
            }
        )
        val proc = VideoGenerationJobProcessor(
            context, db, metadataStore, midFlightProvider, assetCache, pollDelayMs = 0L,
            assetValidator = { VideoAssetValidator.ValidationResult(isValid = true, durationMs = 5000L, width = 1920, height = 1080) }
        )
        val outcome = proc.execute(VideoGenerationJobProcessor.ExecutionInput(jobId, "proj_del_active", "scene_del", "Prompt", "Cinematic", "16:9", 5f, "Dolly In", 0))
        assertTrue(outcome is VideoGenerationJobProcessor.Outcome.Failure)
        assertEquals("JOB_DELETED", (outcome as VideoGenerationJobProcessor.Outcome.Failure).errorCode)
        assertNull("Deleted job must NOT be recreated by worker", db.videoGenerationJobDao().getJobById(jobId))
        assertNull("Deleted job sidecar must be removed", metadataStore.load(jobId))
        assertNotNull("Sibling job sidecar must stay intact", metadataStore.load(siblingJobId))
    }

    @Test
    fun `startup reconciliation handles active cancelled failed verified-asset orphan cleanup and unknown submission`() = runBlocking {
        val scheduler = GenerationJobScheduler(
            context, db, metadataStore, fakeWorkClient, assetCache,
            assetValidator = { VideoAssetValidator.ValidationResult(isValid = true, durationMs = 4000L, width = 1280, height = 720) }
        )

        // 1. Live ENQUEUED job -> kept running, no duplicate enqueue
        val jLive = scheduler.enqueueSceneGeneration("p_rec", sampleScene("s_live"), "Cinematic", "16:9").getOrThrow()

        // 2. WorkInfo CANCELLED -> Room marked CANCELLED
        val jCancelled = scheduler.enqueueSceneGeneration("p_rec", sampleScene("s_canc"), "Cinematic", "16:9").getOrThrow()
        fakeWorkClient.states[GenerationJobScheduler.uniqueWorkName(jCancelled)] = WorkInfo.State.CANCELLED

        // 3. WorkInfo FAILED -> Room marked FAILED
        val jFailed = scheduler.enqueueSceneGeneration("p_rec", sampleScene("s_fail"), "Cinematic", "16:9").getOrThrow()
        fakeWorkClient.states[GenerationJobScheduler.uniqueWorkName(jFailed)] = WorkInfo.State.FAILED

        // 4. Missing WorkInfo with persisted remoteOperationName -> re-enqueued safely
        val jResume = scheduler.enqueueSceneGeneration("p_rec", sampleScene("s_resume"), "Cinematic", "16:9").getOrThrow()
        metadataStore.save(metadataStore.load(jResume)!!.copy(submissionPhase = GenerationSubmissionPhase.REMOTE_OPERATION_ACCEPTED, remoteOperationName = "operations/resume_1"))
        fakeWorkClient.states.remove(GenerationJobScheduler.uniqueWorkName(jResume))

        // 5. Missing WorkInfo with verified asset already on disk -> reconciled to COMPLETED
        val jDone = scheduler.enqueueSceneGeneration("p_rec", sampleScene("s_done"), "Cinematic", "16:9").getOrThrow()
        fakeWorkClient.states.remove(GenerationJobScheduler.uniqueWorkName(jDone))
        val targetVideo = assetCache.getSceneVideoFile("p_rec", "s_done").apply {
            parentFile?.mkdirs()
            writeBytes(ByteArray(2048) { 0x33 })
        }
        assetCache.saveSceneAssetMetadata(
            SceneAsset(jDone, "p_rec", "", "s_done", targetVideo, MediaSourceType.REAL_AI_VIDEO, "Google Veo", "veo-2.0-generate-001", 4f, true)
        )

        // 6. Missing WorkInfo caught in SUBMISSION_IN_FLIGHT (no handle) -> NOT auto-resubmitted!
        val jUnknown = scheduler.enqueueSceneGeneration("p_rec", sampleScene("s_unk"), "Cinematic", "16:9").getOrThrow()
        metadataStore.save(metadataStore.load(jUnknown)!!.copy(submissionPhase = GenerationSubmissionPhase.SUBMISSION_IN_FLIGHT, remoteOperationName = null))
        fakeWorkClient.states.remove(GenerationJobScheduler.uniqueWorkName(jUnknown))

        // 7. Orphan sidecar + stale .tmp file
        val orphanJson = File(metadataStore.storeDir, "job_orphan_999.json").apply { writeText("{}") }
        val staleTmp = File(metadataStore.storeDir, "job_stale.json.tmp").apply { writeText("partial") }

        val enqueuedBefore = fakeWorkClient.enqueued.size
        val report = scheduler.reconcileInterruptedJobs()

        assertEquals(1, report.keptRunningJobs)
        assertEquals(1, report.markedCancelledJobs)
        assertEquals(1, report.markedFailedJobs)
        assertEquals(1, report.reEnqueuedJobs)
        assertEquals(1, report.reconciledCompletedJobs)
        assertEquals(1, report.unknownSubmissionJobs)
        assertEquals(2, report.orphansCleaned)
        assertFalse(orphanJson.exists())
        assertFalse(staleTmp.exists())

        assertEquals(enqueuedBefore + 1, fakeWorkClient.enqueued.size)
        assertEquals(JobStatus.CANCELLED.name, db.videoGenerationJobDao().getJobById(jCancelled)!!.status)
        assertEquals(JobStatus.FAILED.name, db.videoGenerationJobDao().getJobById(jFailed)!!.status)
        assertEquals(JobStatus.COMPLETED.name, db.videoGenerationJobDao().getJobById(jDone)!!.status)
        assertEquals(GenerationJobScheduler.ERROR_CODE_SUBMISSION_OUTCOME_UNKNOWN, db.videoGenerationJobDao().getJobById(jUnknown)!!.errorCode)
        assertEquals(JobStatus.QUEUED.name, db.videoGenerationJobDao().getJobById(jLive)!!.status)
    }

    @Test
    fun `GenerationQueueScreen Retry re-enqueues WorkManager Cancel cancels unique work and Diagnostics stays honest`() {
        val scheduler = GenerationJobScheduler(context, db, metadataStore, fakeWorkClient, assetCache)
        val jobFailedId = runBlocking {
            val id = scheduler.enqueueSceneGeneration("p_ui", sampleScene("s_ui_retry"), "Cinematic", "16:9").getOrThrow()
            fakeWorkClient.states[GenerationJobScheduler.uniqueWorkName(id)] = WorkInfo.State.FAILED
            db.videoGenerationJobDao().updateJobStatusAndError(id, JobStatus.FAILED.name, 0.15f, "HTTP_503", "Server busy", 1)
            id
        }
        val jobDownloadingId = runBlocking {
            val id = scheduler.enqueueSceneGeneration("p_ui", sampleScene("s_ui_dl"), "Cinematic", "16:9").getOrThrow()
            db.videoGenerationJobDao().updateJobProgress(id, JobStatus.DOWNLOADING.name, 0.85f)
            id
        }
        val enqueuedBefore = fakeWorkClient.enqueued.size

        composeTestRule.setContent {
            VisionCutTheme {
                GenerationQueueScreen(
                    onBack = {},
                    scheduler = scheduler
                )
            }
        }

        // Wait for Room Flow emission
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithTag("retry_job_$jobFailedId").fetchSemanticsNodes().isNotEmpty()
        }

        // Retry failed job -> re-enqueues WorkManager, clears error, increments retryCount, sets QUEUED
        composeTestRule.onNodeWithTag("retry_job_$jobFailedId").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            fakeWorkClient.enqueued.size == enqueuedBefore + 1
        }
        runBlocking {
            val retried = db.videoGenerationJobDao().getJobById(jobFailedId)!!
            assertEquals(JobStatus.QUEUED.name, retried.status)
            assertEquals(2, retried.retryCount)
            assertNull(retried.errorMessage)
        }

        // Cancel button must appear for DOWNLOADING state and cancel unique WorkManager task
        composeTestRule.onNodeWithTag("cancel_job_$jobDownloadingId").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cancel_job_$jobDownloadingId").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            fakeWorkClient.cancelledUniqueWork.contains(GenerationJobScheduler.uniqueWorkName(jobDownloadingId)) &&
                runBlocking { db.videoGenerationJobDao().getJobById(jobDownloadingId)?.status == JobStatus.CANCELLED.name }
        }
        runBlocking {
            val cancelled = db.videoGenerationJobDao().getJobById(jobDownloadingId)!!
            assertEquals(JobStatus.CANCELLED.name, cancelled.status)
        }

        // Diagnostics dialog shows real job fields (no hardcoded H.264/PASSED claims)
        composeTestRule.onNodeWithTag("diagnostics_job_$jobFailedId").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            composeTestRule.onAllNodesWithText("Job Diagnostics").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText(jobFailedId).assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("H.264 (AVC) / AAC").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText("PASSED (VideoAssetValidator)").fetchSemanticsNodes().isEmpty())
    }
}
