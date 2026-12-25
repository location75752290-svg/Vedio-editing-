package com.example.engine

import android.Manifest
import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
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
import org.robolectric.shadows.ShadowContentResolver
import java.io.File
import java.io.FileNotFoundException

/**
 * Focused JVM/Robolectric tests for StoryForge Gallery Save Repair (Step 1 Only).
 * Covers M-EXP-02, M-EXP-06, M-EXP-08, M-EXP-11, M-EXP-12, and M-EXP-14.
 *
 * Note: VideoAssetValidator container probing (MediaMetadataRetriever/MediaExtractor)
 * and real hardware MediaStore behavior require verification on a physical Android device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GallerySaveRepairTest {

    private lateinit var context: Context
    private lateinit var tempRoot: File
    private lateinit var fakeProvider: FakeMediaStoreProvider
    private lateinit var exportMaster: ExportMaster

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempRoot = File(context.cacheDir, "gallery_save_test_${System.nanoTime()}").apply { mkdirs() }
        // Clean any pre-existing export temp directory
        File(context.cacheDir, "exports").deleteRecursively()

        fakeProvider = FakeMediaStoreProvider(File(tempRoot, "mediastore_files").apply { mkdirs() })
        val providerInfo = ProviderInfo().apply {
            authority = MediaStore.AUTHORITY
        }
        fakeProvider.attachInfo(context, providerInfo)
        ShadowContentResolver.registerProviderInternal(MediaStore.AUTHORITY, fakeProvider)

        exportMaster = ExportMaster(context)
    }

    @After
    fun tearDown() {
        tempRoot.deleteRecursively()
        File(context.cacheDir, "exports").deleteRecursively()
    }

    private fun createDummySourceFile(name: String = "source.mp4", content: ByteArray = "FAKE_MP4_BYTES_FOR_UNIT_TEST_123456".toByteArray()): File {
        return File(tempRoot, name).apply { writeBytes(content) }
    }

    private fun validStubValidator(): (File) -> VideoAssetValidator.ValidationResult = {
        VideoAssetValidator.ValidationResult(
            isValid = true,
            width = 1920,
            height = 1080,
            durationMs = 3000L,
            mimeType = "video/mp4"
        )
    }

    private fun remainingExportTempFiles(): List<File> {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) return emptyList()
        return dir.listFiles()?.toList().orEmpty()
    }

    @Test
    fun missingOrBlankSourceUri_returnsMissingSourceError_withoutSampleFallback() = runTest {
        val result = exportMaster.exportAndSaveToGalleryInternal(
            projectTitle = "Blank Source Test",
            inputUriString = "   ",
            availableBytesProvider = { 500L * 1024L * 1024L },
            assetValidator = validStubValidator()
        )

        assertFalse(result.success)
        assertEquals(GalleryExportError.MISSING_SOURCE_URI, result.errorCode)
        assertNull(result.contentUri)
        assertEquals(0, fakeProvider.insertCount)
        assertTrue(remainingExportTempFiles().isEmpty())
    }

    @Test
    fun missingSourceFile_returnsSourceUnreadable_andCleansTempFiles() = runTest {
        val missing = File(tempRoot, "does_not_exist.mp4")

        val result = exportMaster.exportAndSaveToGalleryInternal(
            projectTitle = "Missing File",
            inputUriString = Uri.fromFile(missing).toString(),
            availableBytesProvider = { 500L * 1024L * 1024L },
            assetValidator = validStubValidator()
        )

        assertFalse(result.success)
        assertEquals(GalleryExportError.SOURCE_UNREADABLE, result.errorCode)
        assertEquals(0, fakeProvider.insertCount)
        assertTrue(remainingExportTempFiles().isEmpty())
    }

    @Test
    fun emptySourceFile_returnsSourceUnreadable_andCleansTempFiles() = runTest {
        val emptyFile = File(tempRoot, "empty.mp4").apply { createNewFile() }

        val result = exportMaster.exportAndSaveToGalleryInternal(
            projectTitle = "Empty File",
            inputUriString = Uri.fromFile(emptyFile).toString(),
            availableBytesProvider = { 500L * 1024L * 1024L },
            assetValidator = validStubValidator()
        )

        assertFalse(result.success)
        assertEquals(GalleryExportError.SOURCE_UNREADABLE, result.errorCode)
        assertEquals(0, fakeProvider.insertCount)
        assertTrue(remainingExportTempFiles().isEmpty())
    }

    @Test
    fun unsupportedUriScheme_returnsSourceUnreadable_andCleansTempFiles() = runTest {
        val result = exportMaster.exportAndSaveToGalleryInternal(
            projectTitle = "Remote URL",
            inputUriString = "https://example.com/video.mp4",
            availableBytesProvider = { 500L * 1024L * 1024L },
            assetValidator = validStubValidator()
        )

        assertFalse(result.success)
        assertEquals(GalleryExportError.SOURCE_UNREADABLE, result.errorCode)
        assertEquals(0, fakeProvider.insertCount)
        assertTrue(remainingExportTempFiles().isEmpty())
    }

    @Test
    fun invalidVideoAsset_failsBeforeMediaStoreInsert_andCleansTempFiles() = runTest {
        val source = createDummySourceFile()
        var validatorCalled = false

        val result = exportMaster.exportAndSaveToGalleryInternal(
            projectTitle = "Corrupt Asset",
            inputUriString = Uri.fromFile(source).toString(),
            availableBytesProvider = { 500L * 1024L * 1024L },
            assetValidator = {
                validatorCalled = true
                VideoAssetValidator.ValidationResult(
                    isValid = false,
                    errorMessage = "No video track found in media container"
                )
            }
        )

        assertTrue(validatorCalled)
        assertFalse(result.success)
        assertEquals(GalleryExportError.INVALID_VIDEO_ASSET, result.errorCode)
        assertEquals(0, fakeProvider.insertCount)
        assertTrue(remainingExportTempFiles().isEmpty())
    }

    @Test
    fun insufficientStorage_returnsInsufficientStorage_andLeavesNoTempFiles() = runTest {
        val source = createDummySourceFile()

        val result = exportMaster.exportAndSaveToGalleryInternal(
            projectTitle = "Low Storage",
            inputUriString = Uri.fromFile(source).toString(),
            availableBytesProvider = { 1024L }, // Far below safety buffer
            assetValidator = validStubValidator()
        )

        assertFalse(result.success)
        assertEquals(GalleryExportError.INSUFFICIENT_STORAGE, result.errorCode)
        assertEquals(0, fakeProvider.insertCount)
        assertTrue(remainingExportTempFiles().isEmpty())
    }

    @Test
    fun sanitizeExportFileToken_stripsTraversalAndUnsafeCharacters() {
        assertEquals("my_cut_2026", sanitizeExportFileToken("../../my/cut\\2026"))
        assertEquals("Project", sanitizeExportFileToken("///..\\..///"))
        assertEquals("Project", sanitizeExportFileToken("   "))
        assertEquals("Scene_1_Final", sanitizeExportFileToken("Scene: 1 * Final?!"))
        val longResult = sanitizeExportFileToken("a".repeat(120), maxLength = 32)
        assertEquals(32, longResult.length)
        assertFalse(longResult.contains(".."))
        assertFalse(longResult.contains("/"))
    }

    @Test
    fun requiredGalleryWritePermission_matchesAndroidApiLevels() {
        assertEquals(Manifest.permission.WRITE_EXTERNAL_STORAGE, requiredGalleryWritePermission(Build.VERSION_CODES.N))
        assertEquals(Manifest.permission.WRITE_EXTERNAL_STORAGE, requiredGalleryWritePermission(Build.VERSION_CODES.P))
        assertNull(requiredGalleryWritePermission(Build.VERSION_CODES.Q))
        assertNull(requiredGalleryWritePermission(Build.VERSION_CODES.UPSIDE_DOWN_CAKE))
        assertTrue(hasLegacyGalleryWritePermission(context, Build.VERSION_CODES.Q))
    }

    @Test
    fun legacyPermissionDeniedOnApi28_returnsStoragePermissionRequired() = runTest {
        val source = createDummySourceFile()

        val result = exportMaster.exportAndSaveToGalleryInternal(
            projectTitle = "Legacy Denied",
            inputUriString = Uri.fromFile(source).toString(),
            sdkInt = Build.VERSION_CODES.P,
            storagePermissionCheck = { _, _ -> false },
            availableBytesProvider = { 500L * 1024L * 1024L },
            assetValidator = validStubValidator()
        )

        assertFalse(result.success)
        assertEquals(GalleryExportError.STORAGE_PERMISSION_REQUIRED, result.errorCode)
        assertEquals(0, fakeProvider.insertCount)
        assertTrue(remainingExportTempFiles().isEmpty())
    }

    @Test
    fun unknownThermalTemperature_returnsNull_andDoesNotThrottle() {
        // Ensure no sticky battery temperature broadcast exists or temperature extra is absent
        context.removeStickyBroadcast(Intent(Intent.ACTION_BATTERY_CHANGED))
        val unknownTemp = DeviceThermalEngine.getDeviceTemperature(context)
        assertNull(unknownTemp)

        var toasted = false
        DeviceThermalEngine.evaluateThermalCooling(unknownTemp) { toasted = true }
        assertFalse(toasted)

        var callbackTriggered = false
        checkDeviceThermalAndCool(
            deviceTemp = unknownTemp,
            showToast = { toasted = true },
            autoReduceBitrate = { callbackTriggered = true }
        )
        assertFalse(toasted)
        assertFalse(callbackTriggered)

        // When a real positive temperature IS present, verify real Celsius conversion
        val stickyIntent = Intent(Intent.ACTION_BATTERY_CHANGED).apply {
            putExtra(BatteryManager.EXTRA_TEMPERATURE, 354) // 35.4 C
        }
        @Suppress("DEPRECATION")
        context.sendStickyBroadcast(stickyIntent)
        val realTemp = DeviceThermalEngine.getDeviceTemperature(context)
        assertNotNull(realTemp)
        assertEquals(35.4f, realTemp!!, 0.01f)
        context.removeStickyBroadcast(stickyIntent)
    }

    @Test
    fun mediaStoreNullFileDescriptor_deletesPendingRow_andReturnsWriteFailed() {
        val source = createDummySourceFile()
        fakeProvider.returnNullPfdForWrite = true

        val result = saveVideoToMediaStoreInternal(
            context = context,
            sourceFile = source,
            projectTitle = "Null PFD",
            sdkInt = Build.VERSION_CODES.Q,
            storagePermissionCheck = { _, _ -> true },
            assetValidator = validStubValidator()
        )

        assertTrue(result.isFailure)
        val ex = result.exceptionOrNull() as GalleryExportException
        assertEquals(GalleryExportError.MEDIASTORE_WRITE_FAILED, ex.errorCode)
        assertEquals(1, fakeProvider.deletedUris.size)
        assertTrue(fakeProvider.rows.isEmpty())
    }

    @Test
    fun mediaStoreUnreadableReadBackStream_deletesPendingRow_andReturnsVerificationFailed() {
        val source = createDummySourceFile()
        fakeProvider.returnNullPfdForRead = true

        val result = saveVideoToMediaStoreInternal(
            context = context,
            sourceFile = source,
            projectTitle = "Unreadable Stream",
            sdkInt = Build.VERSION_CODES.Q,
            storagePermissionCheck = { _, _ -> true },
            assetValidator = validStubValidator()
        )

        assertTrue(result.isFailure)
        val ex = result.exceptionOrNull() as GalleryExportException
        assertEquals(GalleryExportError.MEDIASTORE_VERIFICATION_FAILED, ex.errorCode)
        assertEquals(1, fakeProvider.deletedUris.size)
        assertTrue(fakeProvider.rows.isEmpty())
    }

    @Test
    fun mediaStoreInvalidMimeType_deletesPendingRow_andReturnsVerificationFailed() {
        val source = createDummySourceFile()
        fakeProvider.mimeTypeOverride = "text/plain"

        val result = saveVideoToMediaStoreInternal(
            context = context,
            sourceFile = source,
            projectTitle = "Wrong Mime",
            sdkInt = Build.VERSION_CODES.Q,
            storagePermissionCheck = { _, _ -> true },
            assetValidator = validStubValidator()
        )

        assertTrue(result.isFailure)
        val ex = result.exceptionOrNull() as GalleryExportException
        assertEquals(GalleryExportError.MEDIASTORE_VERIFICATION_FAILED, ex.errorCode)
        assertEquals(1, fakeProvider.deletedUris.size)
        assertTrue(fakeProvider.rows.isEmpty())
    }

    @Test
    fun mediaStoreFinalizeZeroRows_deletesPendingRow_andReturnsFinalizeFailed() {
        val source = createDummySourceFile()
        fakeProvider.updateRowsOverride = 0

        val result = saveVideoToMediaStoreInternal(
            context = context,
            sourceFile = source,
            projectTitle = "Finalize Fail",
            sdkInt = Build.VERSION_CODES.Q,
            storagePermissionCheck = { _, _ -> true },
            assetValidator = validStubValidator()
        )

        assertTrue(result.isFailure)
        val ex = result.exceptionOrNull() as GalleryExportException
        assertEquals(GalleryExportError.MEDIASTORE_FINALIZE_FAILED, ex.errorCode)
        assertEquals(1, fakeProvider.deletedUris.size)
        assertTrue(fakeProvider.rows.isEmpty())
    }

    @Test
    fun mediaStoreSizeMismatch_deletesPendingRow_andReturnsByteCountMismatch() {
        val source = createDummySourceFile()
        fakeProvider.reportedSizeDelta = -5L

        val result = saveVideoToMediaStoreInternal(
            context = context,
            sourceFile = source,
            projectTitle = "Size Mismatch",
            sdkInt = Build.VERSION_CODES.Q,
            storagePermissionCheck = { _, _ -> true },
            assetValidator = validStubValidator()
        )

        assertTrue(result.isFailure)
        val ex = result.exceptionOrNull() as GalleryExportException
        assertEquals(GalleryExportError.BYTE_COUNT_MISMATCH, ex.errorCode)
        assertEquals(1, fakeProvider.deletedUris.size)
        assertTrue(fakeProvider.rows.isEmpty())
    }

    @Test
    fun exportAndSaveToGallery_validSource_commitsPendingZero_verifiesBytes_andCleansTempFile() = runTest {
        val payload = ByteArray(100_000) { idx -> (idx % 251).toByte() }
        val source = createDummySourceFile("valid_clip.mp4", payload)

        val result = exportMaster.exportAndSaveToGalleryInternal(
            projectTitle = "../Valid Cut: 2026!",
            inputUriString = Uri.fromFile(source).toString(),
            sdkInt = Build.VERSION_CODES.Q,
            storagePermissionCheck = { _, _ -> true },
            availableBytesProvider = { 500L * 1024L * 1024L },
            assetValidator = validStubValidator()
        )

        assertTrue(result.success)
        assertNull(result.errorCode)
        assertNotNull(result.contentUri)
        assertEquals(payload.size.toLong(), result.fileSizeBytes)
        assertFalse(result.displayName.contains(".."))
        assertFalse(result.displayName.contains("/"))
        assertTrue(fakeProvider.deletedUris.isEmpty())

        val row = fakeProvider.rows[result.contentUri]
        assertNotNull(row)
        assertEquals(1, row!!.initialPending)
        assertEquals(0, row.values.getAsInteger(MediaStore.Video.Media.IS_PENDING))
        assertTrue(row.backingFile.readBytes().contentEquals(payload))
        assertTrue(remainingExportTempFiles().isEmpty())
    }

    @Test
    fun saveVideoToMediaStore_api28_skipsIsPendingAndSucceeds() {
        val source = createDummySourceFile("legacy_clip.mp4")

        val result = saveVideoToMediaStoreInternal(
            context = context,
            sourceFile = source,
            projectTitle = "Legacy Save",
            sdkInt = Build.VERSION_CODES.P,
            storagePermissionCheck = { _, _ -> true },
            assetValidator = validStubValidator()
        )

        assertTrue(result.isSuccess)
        val uri = result.getOrThrow()
        val row = fakeProvider.rows[uri]
        assertNotNull(row)
        assertNull(row!!.initialPending)
        assertTrue(row.backingFile.readBytes().contentEquals(source.readBytes()))
        assertTrue(fakeProvider.deletedUris.isEmpty())
    }

    private class FakeMediaStoreProvider(private val storageDir: File) : ContentProvider() {
        data class Row(
            val id: Long,
            val values: ContentValues,
            val backingFile: File,
            val initialPending: Int?
        )

        private var nextId = 1L
        var insertCount = 0
        var returnNullPfdForWrite = false
        var returnNullPfdForRead = false
        var mimeTypeOverride: String? = null
        var updateRowsOverride: Int? = null
        var reportedSizeDelta: Long = 0L

        val rows = linkedMapOf<Uri, Row>()
        val deletedUris = mutableListOf<Uri>()

        override fun onCreate(): Boolean = true

        override fun insert(uri: Uri, values: ContentValues?): Uri? {
            insertCount++
            val id = nextId++
            val itemUri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
            val file = File(storageDir, "row_$id.mp4")
            val copyValues = ContentValues(values ?: ContentValues())
            val initialPending = if (copyValues.containsKey(MediaStore.Video.Media.IS_PENDING)) {
                copyValues.getAsInteger(MediaStore.Video.Media.IS_PENDING)
            } else {
                null
            }
            rows[itemUri] = Row(id, copyValues, file, initialPending)
            return itemUri
        }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
            val row = rows[uri] ?: throw FileNotFoundException("No row for $uri")
            return if (mode.contains("w")) {
                if (returnNullPfdForWrite) {
                    null
                } else {
                    ParcelFileDescriptor.open(
                        row.backingFile,
                        ParcelFileDescriptor.MODE_READ_WRITE or
                            ParcelFileDescriptor.MODE_CREATE or
                            ParcelFileDescriptor.MODE_TRUNCATE
                    )
                }
            } else {
                if (returnNullPfdForRead) {
                    null
                } else {
                    ParcelFileDescriptor.open(row.backingFile, ParcelFileDescriptor.MODE_READ_ONLY)
                }
            }
        }

        override fun getType(uri: Uri): String? {
            return mimeTypeOverride ?: rows[uri]?.values?.getAsString(MediaStore.Video.Media.MIME_TYPE)
        }

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?
        ): Int {
            updateRowsOverride?.let { return it }
            val row = rows[uri] ?: return 0
            values?.let { row.values.putAll(it) }
            return 1
        }

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
            deletedUris.add(uri)
            val removed = rows.remove(uri)
            removed?.backingFile?.delete()
            return if (removed != null) 1 else 0
        }

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ): Cursor {
            val cols = projection ?: arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.SIZE
            )
            val cursor = MatrixCursor(cols)
            val row = rows[uri] ?: return cursor
            val data = cols.map { col ->
                when (col) {
                    MediaStore.Video.Media._ID -> row.id
                    MediaStore.Video.Media.DISPLAY_NAME -> row.values.getAsString(MediaStore.Video.Media.DISPLAY_NAME)
                    MediaStore.Video.Media.SIZE -> (row.backingFile.length() + reportedSizeDelta).coerceAtLeast(0L)
                    else -> null
                }
            }.toTypedArray()
            cursor.addRow(data)
            return cursor
        }
    }
}
