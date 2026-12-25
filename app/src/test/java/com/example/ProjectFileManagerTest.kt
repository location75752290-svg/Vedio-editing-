package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.VisionCutProjectData
import com.example.engine.ProjectFileManager
import com.example.engine.VcpErrorReason
import com.example.engine.VcpLoadResult
import kotlinx.coroutines.runBlocking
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
class ProjectFileManagerTest {

    private lateinit var context: Context
    private val createdFiles = mutableListOf<File>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        cleanProjectDirs()
    }

    @After
    fun tearDown() {
        createdFiles.forEach { if (it.exists()) it.delete() }
        createdFiles.clear()
        cleanProjectDirs()
    }

    private fun cleanProjectDirs() {
        ProjectFileManager.getAllowedProjectsDirs(context).forEach { dir ->
            if (dir.exists()) {
                dir.listFiles()?.forEach { it.delete() }
            }
        }
        val thumbDir = ProjectFileManager.getThumbnailsDir(context)
        if (thumbDir.exists()) {
            thumbDir.listFiles()?.forEach { it.delete() }
        }
    }

    private fun sampleProject(
        id: String = "proj_alpha_123",
        name: String = "Alpha Edit",
        filePath: String = "",
        thumbnailPath: String = ""
    ) = VisionCutProjectData(
        id = id,
        name = name,
        createdTimeMs = 1_700_000_000_000L,
        lastModifiedMs = 1_700_000_000_000L,
        videoUri = "",
        videoDurationMs = 15_000L,
        playheadPositionMs = 2_000L,
        speed = 1.5f,
        thumbnailPath = thumbnailPath,
        filePath = filePath
    )

    @Test
    fun `saveProject updates existing file atomically without duplicates or leftover temp files`() = runBlocking {
        val initial = sampleProject(name = "My Reel")
        val firstFile = ProjectFileManager.saveProject(context, initial)
        assertTrue(firstFile.exists())
        assertTrue(firstFile.length() > 0L)

        // Save again with same id and explicit filePath + updated speed
        val updated = initial.copy(speed = 2.0f, filePath = firstFile.absolutePath)
        val secondFile = ProjectFileManager.saveProject(context, updated)

        assertEquals(firstFile.canonicalPath, secondFile.canonicalPath)

        // Save again WITHOUT filePath but same id and name -> still updates same file
        val thirdFile = ProjectFileManager.saveProject(context, initial.copy(speed = 0.75f))
        assertEquals(firstFile.canonicalPath, thirdFile.canonicalPath)

        val dirFiles = firstFile.parentFile?.listFiles().orEmpty()
        assertEquals(1, dirFiles.size)
        assertFalse(dirFiles.any { it.name.endsWith(".tmp") || it.name.endsWith(".bak") })

        val loaded = ProjectFileManager.loadProjectFromFile(thirdFile)
        assertNotNull(loaded)
        assertEquals(0.75f, loaded!!.speed, 0.001f)
        assertEquals("1.8", loaded.version)
    }

    @Test
    fun `corrupt empty incomplete and incompatible vcp files are rejected safely`() = runBlocking {
        val projectsDir = ProjectFileManager.getProjectsDir(context)

        val emptyFile = File(projectsDir, "empty.vcp").apply { writeText("") }
        val corruptFile = File(projectsDir, "corrupt.vcp").apply { writeText("{not-valid-json") }
        val incompleteFile = File(projectsDir, "incomplete.vcp").apply { writeText("""{"version":"1.8","name":"NoId"}""") }
        val incompatibleFile = File(projectsDir, "v2.vcp").apply {
            writeText("""{"version":"2.0","id":"x","name":"Future","videoUri":"","createdTimeMs":1,"lastModifiedMs":1,"videoDurationMs":1000}""")
        }
        val wrongTypeFile = File(projectsDir, "wrongtype.vcp").apply {
            writeText("""{"version":"1.8","id":"x","name":"Bad","cuts":"not-an-array"}""")
        }
        val validFile = ProjectFileManager.saveProject(context, sampleProject(id = "good_1", name = "Good"))

        assertEquals(VcpErrorReason.EMPTY_FILE, (ProjectFileManager.loadProjectResultFromFile(emptyFile) as VcpLoadResult.Error).reason)
        assertEquals(VcpErrorReason.CORRUPT_JSON, (ProjectFileManager.loadProjectResultFromFile(corruptFile) as VcpLoadResult.Error).reason)
        assertEquals(VcpErrorReason.INCOMPLETE_DATA, (ProjectFileManager.loadProjectResultFromFile(incompleteFile) as VcpLoadResult.Error).reason)
        assertEquals(VcpErrorReason.INCOMPATIBLE_VERSION, (ProjectFileManager.loadProjectResultFromFile(incompatibleFile) as VcpLoadResult.Error).reason)
        assertEquals(VcpErrorReason.CORRUPT_JSON, (ProjectFileManager.loadProjectResultFromFile(wrongTypeFile) as VcpLoadResult.Error).reason)

        assertNull(ProjectFileManager.loadProjectFromFile(corruptFile))
        assertTrue(ProjectFileManager.loadProjectResultFromFile(validFile) is VcpLoadResult.Success)

        // listSavedProjects must skip invalid files without crashing and still return the valid project
        val listed = ProjectFileManager.listSavedProjects(context)
        assertEquals(1, listed.size)
        assertEquals("good_1", listed.first().id)
    }

    @Test
    fun `partial json with explicit nulls deserializes without null crashes`() {
        val raw = """{"version":"1.8","id":"null_safe_1","name":"NullSafe","videoUri":null,"cuts":null,"crop":null,"filters":null,"bgRemover":null}"""
        val result = ProjectFileManager.parseAndValidateVcpJson(raw)
        assertTrue(result is VcpLoadResult.Success)
        val project = (result as VcpLoadResult.Success).project
        assertEquals("", project.videoUri)
        assertTrue(project.cuts.isEmpty())
        assertEquals("Original", project.crop.ratio)
        assertEquals("None", project.filters.filterName)
        assertEquals("green_screen", project.bgRemover.mode)
        assertEquals(1.0f, project.speed, 0.001f)
    }

    @Test
    fun `oversized vcp file and uri are rejected`() = runBlocking {
        val oversized = File(context.cacheDir, "huge.vcp")
        createdFiles.add(oversized)
        oversized.outputStream().use { out ->
            val chunk = ByteArray(1024 * 1024) { 'a'.code.toByte() }
            repeat(11) { out.write(chunk) } // 11 MB > 10 MB limit
        }

        val fileResult = ProjectFileManager.loadProjectResultFromFile(oversized)
        assertTrue(fileResult is VcpLoadResult.Error)
        assertEquals(VcpErrorReason.TOO_LARGE, (fileResult as VcpLoadResult.Error).reason)

        val uriResult = ProjectFileManager.loadProjectResultFromUri(context, Uri.fromFile(oversized))
        assertTrue(uriResult is VcpLoadResult.Error)
        assertEquals(VcpErrorReason.TOO_LARGE, (uriResult as VcpLoadResult.Error).reason)
    }

    @Test
    fun `canonical path validation blocks deletion and sharing outside allowed dirs`() = runBlocking {
        val outsideProject = File(context.cacheDir, "secret.vcp").apply { writeText("""{"id":"s","name":"s"}""") }
        val outsideThumb = File(context.cacheDir, "keep_me.jpg").apply { writeText("keep") }
        createdFiles.add(outsideProject)
        createdFiles.add(outsideThumb)

        // Path traversal attempt inside project path string
        val traversalPath = File(ProjectFileManager.getProjectsDir(context), "../../cache/secret.vcp").path
        val malicious = sampleProject(id = "mal_1", name = "Mal", filePath = traversalPath, thumbnailPath = outsideThumb.absolutePath)

        val deleted = ProjectFileManager.deleteProject(context, malicious)
        assertFalse(deleted)
        assertTrue("Outside project file must NOT be deleted", outsideProject.exists())
        assertTrue("Outside thumbnail must NOT be deleted", outsideThumb.exists())

        val shared = ProjectFileManager.shareProjectFile(context, malicious)
        assertFalse("Outside project file must NOT be shared", shared)

        // Valid project inside allowed dir deletes cleanly
        val saved = ProjectFileManager.saveProject(context, sampleProject(id = "ok_del", name = "Ok"))
        val validThumb = File(ProjectFileManager.getThumbnailsDir(context), "thumb_ok_del.jpg").apply { writeText("jpg") }
        assertTrue(saved.exists())
        assertTrue(validThumb.exists())
        val deletedOk = ProjectFileManager.deleteProject(
            context,
            sampleProject(id = "ok_del", name = "Ok", filePath = saved.absolutePath, thumbnailPath = validThumb.absolutePath)
        )
        assertTrue(deletedOk)
        assertFalse(saved.exists())
        assertFalse(validThumb.exists())
    }

    @Test
    fun `prefix bypass directory is rejected by isWithinDirectory`() {
        val baseDir = File(context.cacheDir, "Projects").apply { mkdirs() }
        val siblingDir = File(context.cacheDir, "ProjectsEvil").apply { mkdirs() }
        val evilFile = File(siblingDir, "bypass.vcp").apply { writeText("{}") }
        createdFiles.add(evilFile)

        assertFalse(ProjectFileManager.isWithinDirectory(evilFile, baseDir))
        assertTrue(ProjectFileManager.isWithinDirectory(File(baseDir, "legit.vcp"), baseDir))
    }

    @Test
    fun `createDemoProjectsIfEmpty never emits broken raw demo_video uri`() = runBlocking {
        val demos = ProjectFileManager.createDemoProjectsIfEmpty(context)
        assertEquals(2, demos.size)
        demos.forEach { proj ->
            assertFalse("Must not reference missing raw/demo_video", proj.videoUri.contains("/raw/demo_video"))
            assertFalse("Must not invent external network fallback URL", proj.videoUri.startsWith("http"))
            if (proj.videoUri.isNotBlank()) {
                val parsed = Uri.parse(proj.videoUri)
                assertEquals("file", parsed.scheme)
                assertTrue(File(parsed.path!!).exists())
            }
        }
    }

    @Test
    fun `listSavedProjects deduplicates legacy duplicate project ids keeping newest`() = runBlocking {
        val dir = ProjectFileManager.getProjectsDir(context)
        val older = File(dir, "Legacy_1000.vcp").apply {
            writeText("""{"version":"1.8","id":"same_id","name":"Old","videoUri":"","createdTimeMs":1000,"lastModifiedMs":1000,"videoDurationMs":1000}""")
        }
        val newer = File(dir, "Legacy_2000.vcp").apply {
            writeText("""{"version":"1.8","id":"same_id","name":"New","videoUri":"","createdTimeMs":1000,"lastModifiedMs":2000,"videoDurationMs":1000}""")
        }
        assertTrue(older.exists() && newer.exists())

        val listed = ProjectFileManager.listSavedProjects(context)
        assertEquals(1, listed.size)
        assertEquals("New", listed.first().name)
    }
}
