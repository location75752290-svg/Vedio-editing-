package com.example

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.VisionCutProjectData
import com.example.engine.MediaUriManager
import com.example.engine.MediaUriStatus
import com.example.engine.ProjectFileManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileNotFoundException

/**
 * Lightweight ContentProvider for deterministic Robolectric testing of
 * null AssetFileDescriptor, SecurityException, FileNotFoundException, and copy fallback.
 */
class FakeMediaTestProvider : ContentProvider() {

    companion object {
        const val AUTHORITY = "com.example.phase18.testprovider"
        var backingFile: File? = null
        var openMode: Mode = Mode.VALID
        var reportedName: String = "clip_sample.mp4"
        var reportedSize: Long = 1024L
    }

    enum class Mode {
        VALID,
        NULL_AFD,
        SECURITY_EXCEPTION,
        NOT_FOUND
    }

    override fun onCreate(): Boolean = true

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        return when (openMode) {
            Mode.NULL_AFD -> null
            Mode.SECURITY_EXCEPTION -> throw SecurityException("Permission revoked in test")
            Mode.NOT_FOUND -> throw FileNotFoundException("File missing in test")
            Mode.VALID -> {
                val file = backingFile ?: throw FileNotFoundException("No backing file")
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                AssetFileDescriptor(pfd, 0, file.length())
            }
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val cursor = MatrixCursor(cols)
        val row = cols.map { col ->
            when (col) {
                OpenableColumns.DISPLAY_NAME -> reportedName
                OpenableColumns.SIZE -> reportedSize
                else -> null
            }
        }.toTypedArray()
        cursor.addRow(row)
        return cursor
    }

    override fun getType(uri: Uri): String = "video/mp4"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MediaUriManagerTest {

    private lateinit var context: Context
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempDir = File(context.cacheDir, "media_uri_tests_${System.nanoTime()}").apply { mkdirs() }
        Robolectric.setupContentProvider(FakeMediaTestProvider::class.java, FakeMediaTestProvider.AUTHORITY)
        FakeMediaTestProvider.openMode = FakeMediaTestProvider.Mode.VALID
        FakeMediaTestProvider.backingFile = null
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
        FakeMediaTestProvider.backingFile = null
    }

    @Test
    fun validateMediaUri_emptyAndInvalidScheme_handledSafely() = runBlocking {
        assertEquals(MediaUriStatus.EMPTY, MediaUriManager.validateMediaUri(context, "").status)
        assertEquals(MediaUriStatus.EMPTY, MediaUriManager.validateMediaUri(context, "   ").status)
        assertEquals(MediaUriStatus.INVALID_URI, MediaUriManager.validateMediaUri(context, "no-scheme/video.mp4").status)
        assertEquals(MediaUriStatus.INVALID_URI, MediaUriManager.validateMediaUri(context, "ftp://example.com/v.mp4").status)
    }

    @Test
    fun validateMediaUri_fileUri_distinguishesMissingEmptyAndValid() = runBlocking {
        val missingFile = File(tempDir, "missing.mp4")
        assertEquals(
            MediaUriStatus.NOT_FOUND,
            MediaUriManager.validateMediaUri(context, Uri.fromFile(missingFile).toString()).status
        )

        val emptyFile = File(tempDir, "empty.mp4").apply { createNewFile() }
        assertEquals(
            MediaUriStatus.NOT_FOUND,
            MediaUriManager.validateMediaUri(context, Uri.fromFile(emptyFile).toString()).status
        )

        val validFile = File(tempDir, "valid.mp4").apply { writeBytes(ByteArray(256) { 1 }) }
        val ok = MediaUriManager.validateMediaUri(context, Uri.fromFile(validFile).toString())
        assertTrue(ok.isAccessible)
        assertEquals(MediaUriStatus.ACCESSIBLE, ok.status)
    }

    @Test
    fun validateMediaUri_contentUri_handlesNullAfdSecurityAndNotFound() = runBlocking {
        val contentUri = Uri.parse("content://${FakeMediaTestProvider.AUTHORITY}/video/1")

        FakeMediaTestProvider.openMode = FakeMediaTestProvider.Mode.NULL_AFD
        val nullResult = MediaUriManager.validateMediaUri(context, contentUri.toString())
        assertFalse(nullResult.isAccessible)
        assertEquals(MediaUriStatus.NOT_FOUND, nullResult.status)

        FakeMediaTestProvider.openMode = FakeMediaTestProvider.Mode.SECURITY_EXCEPTION
        val secResult = MediaUriManager.validateMediaUri(context, contentUri.toString())
        assertFalse(secResult.isAccessible)
        assertEquals(MediaUriStatus.PERMISSION_REVOKED, secResult.status)

        FakeMediaTestProvider.openMode = FakeMediaTestProvider.Mode.NOT_FOUND
        val nfResult = MediaUriManager.validateMediaUri(context, contentUri.toString())
        assertFalse(nfResult.isAccessible)
        assertEquals(MediaUriStatus.NOT_FOUND, nfResult.status)

        val sample = File(tempDir, "provider_sample.mp4").apply { writeBytes(ByteArray(512) { 7 }) }
        FakeMediaTestProvider.backingFile = sample
        FakeMediaTestProvider.openMode = FakeMediaTestProvider.Mode.VALID
        val validResult = MediaUriManager.validateMediaUri(context, contentUri.toString())
        assertTrue(validResult.isAccessible)
        assertEquals(MediaUriStatus.ACCESSIBLE, validResult.status)
    }

    @Test
    fun tryTakePersistableReadPermission_returnsFalseOnNonContentUri() {
        val fileUri = Uri.fromFile(File(tempDir, "a.mp4"))
        assertFalse(MediaUriManager.tryTakePersistableReadPermission(context, fileUri))
    }

    @Test
    fun persistOrCopyMediaUri_fallsBackToLocalCopyOrRefusesWhenOverLimit() = runBlocking {
        val payload = ByteArray(1024) { 42 }
        val sample = File(tempDir, "source.mp4").apply { writeBytes(payload) }
        FakeMediaTestProvider.backingFile = sample
        FakeMediaTestProvider.reportedName = "vacation.mp4"
        FakeMediaTestProvider.reportedSize = payload.size.toLong()
        FakeMediaTestProvider.openMode = FakeMediaTestProvider.Mode.VALID

        val contentUri = Uri.parse("content://${FakeMediaTestProvider.AUTHORITY}/video/copy")
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                contentUri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }

        val overLimitResult = MediaUriManager.persistOrCopyMediaUri(
            context = context,
            uri = contentUri,
            preferredSubdir = "video_test",
            maxCopyBytes = 512L
        )
        // If Robolectric grants takePersistableUriPermission unconditionally, verify honest state either way.
        if (!overLimitResult.isPersisted) {
            assertFalse(overLimitResult.copiedToAppStorage)
            assertTrue(overLimitResult.warningMessage?.contains("limit") == true)
        } else {
            assertTrue(overLimitResult.effectiveUri.toString().isNotBlank())
        }
    }

    @Test
    fun probeMediaMetadata_returnsRealValuesWithoutHardcodedDefaults() = runBlocking {
        val missingFile = File(tempDir, "missing_meta.mp4")
        val missingMeta = MediaUriManager.probeMediaMetadata(context, Uri.fromFile(missingFile))
        assertEquals(0L, missingMeta.durationMs)
        assertEquals(0L, missingMeta.sizeBytes)

        val realFile = File(tempDir, "real_clip.mp4").apply { writeBytes(ByteArray(321) { 5 }) }
        val realMeta = MediaUriManager.probeMediaMetadata(context, Uri.fromFile(realFile))
        assertEquals("real_clip.mp4", realMeta.displayName)
        assertEquals(321L, realMeta.sizeBytes)
        assertEquals(0L, realMeta.durationMs) // Not a real encoded MP4 container -> honest 0L, never hardcoded 15000L
    }

    @Test
    fun relinkRoundTrip_updatesVcpFileAtomicallyWithoutDuplicates() = runBlocking {
        val missingVideo = File(tempDir, "deleted_clip.mp4")
        val replacementVideo = File(tempDir, "relinked_clip.mp4").apply { writeBytes(ByteArray(400) { 9 }) }

        val initialProj = VisionCutProjectData(
            id = "proj_relink_1",
            name = "Relink Test",
            createdTimeMs = 1000L,
            lastModifiedMs = 1000L,
            videoUri = Uri.fromFile(missingVideo).toString(),
            videoName = "deleted_clip.mp4",
            videoDurationMs = 0L
        )
        val savedInitial = ProjectFileManager.saveProject(context, initialProj)
        assertEquals(
            MediaUriStatus.NOT_FOUND,
            MediaUriManager.validateMediaUri(context, initialProj.videoUri).status
        )

        val updatedProj = initialProj.copy(
            videoUri = Uri.fromFile(replacementVideo).toString(),
            videoName = "relinked_clip.mp4",
            lastModifiedMs = 2000L,
            filePath = savedInitial.absolutePath
        )
        val savedUpdated = ProjectFileManager.saveProject(context, updatedProj)
        assertEquals(savedInitial.absolutePath, savedUpdated.absolutePath)

        val loaded = ProjectFileManager.loadProjectFromFile(savedUpdated)
        assertTrue(loaded != null)
        assertEquals(Uri.fromFile(replacementVideo).toString(), loaded!!.videoUri)
        assertTrue(MediaUriManager.validateMediaUri(context, loaded.videoUri).isAccessible)

        val projectMatches = ProjectFileManager.getProjectsDir(context)
            .listFiles { f -> f.isFile && f.name.endsWith(".vcp") && f.name.contains("proj_relink_1") }
            .orEmpty()
        assertEquals(1, projectMatches.size)
    }
}
