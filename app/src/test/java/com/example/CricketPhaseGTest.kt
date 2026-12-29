package com.example

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.domain.db.AppDatabase
import com.example.domain.model.BroadcastProductionProject
import com.example.domain.repository.CricketProRepository
import com.example.engine.CricketBroadcastExportState
import com.example.engine.CricketBroadcastExporter
import com.example.engine.MediaUriManager
import java.io.File
import kotlinx.coroutines.Dispatchers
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
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * Phase G verification tests covering:
 * - D-A1: SAF persistence fallback copying into app-private cricket storage & refusing unpersisted URIs.
 * - D-A2: Export cancellation idempotency, once-only terminal state, and safe bitmap lifecycle.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CricketPhaseGTest {

    private lateinit var context: Context
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempDir = File(context.cacheDir, "cricket_phase_g_${System.nanoTime()}").apply { mkdirs() }
        Robolectric.setupContentProvider(FakeMediaTestProvider::class.java, FakeMediaTestProvider.AUTHORITY)
        FakeMediaTestProvider.openMode = FakeMediaTestProvider.Mode.VALID
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
        FakeMediaTestProvider.backingFile = null
    }

    @Test
    fun persistOrCopyMediaUriInternalCopiesToCricketSubdirWhenPersistPermissionDenied() = runBlocking {
        val payload = ByteArray(512) { 0x3A }
        val sourceFile = File(tempDir, "batting_raw.mp4").apply { writeBytes(payload) }
        FakeMediaTestProvider.backingFile = sourceFile
        FakeMediaTestProvider.reportedName = "batting_raw.mp4"
        FakeMediaTestProvider.reportedSize = payload.size.toLong()
        val contentUri = Uri.parse("content://${FakeMediaTestProvider.AUTHORITY}/cricket/1")

        val result = MediaUriManager.persistOrCopyMediaUriInternal(
            context = context,
            uri = contentUri,
            preferredSubdir = "cricket",
            persistPermission = { _, _ -> false }
        )

        assertTrue("Fallback local copy must be marked persisted", result.isPersisted)
        assertTrue("Fallback must copy to app-private storage", result.copiedToAppStorage)
        assertEquals("file", result.effectiveUri.scheme)
        val copiedFile = File(result.effectiveUri.path!!)
        assertTrue(copiedFile.exists())
        assertTrue(copiedFile.absolutePath.contains("cricket"))
        assertEquals(payload.size.toLong(), copiedFile.length())
        copiedFile.delete()
        Unit
    }

    @Test
    fun persistOrCopyMediaUriInternalReturnsHonestFailureWhenProviderUnreadable() = runBlocking {
        FakeMediaTestProvider.openMode = FakeMediaTestProvider.Mode.SECURITY_EXCEPTION
        val contentUri = Uri.parse("content://${FakeMediaTestProvider.AUTHORITY}/cricket/denied")

        val result = MediaUriManager.persistOrCopyMediaUriInternal(
            context = context,
            uri = contentUri,
            preferredSubdir = "cricket",
            persistPermission = { _, _ -> false }
        )

        assertFalse(result.isPersisted)
        assertFalse(result.copiedToAppStorage)
        assertNotNull(result.warningMessage)
    }

    @Test
    fun repositoryWithoutContextReportsUnpersistedHonestly() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repoNoCtx = CricketProRepository(db.cricketDao(), context = null, ioDispatcher = Dispatchers.Unconfined)
            val uri = Uri.parse("content://${FakeMediaTestProvider.AUTHORITY}/cricket/noctx")
            val result = repoNoCtx.persistOrCopyMediaUri(uri, preferredSubdir = "cricket")
            assertFalse(result.isPersisted)
            assertFalse(result.copiedToAppStorage)
            assertNotNull(result.warningMessage)
        } finally {
            db.close()
        }
    }

    @Test
    fun startBroadcastMp4ExportRejectsMissingFileUriWithoutFakeSuccess() {
        val missing = File(tempDir, "nonexistent_source.mp4")
        val states = mutableListOf<CricketBroadcastExportState>()
        val handle = CricketBroadcastExporter.startBroadcastMp4Export(
            context = context,
            sourceUriString = Uri.fromFile(missing).toString(),
            project = BroadcastProductionProject(matchId = "m_missing")
        ) { states.add(it) }

        assertNull(handle)
        assertEquals(1, states.size)
        assertTrue(states.first() is CricketBroadcastExportState.Failed)
    }

    @Test
    fun exportCancelIsIdempotentAndEmitsSingleTerminalFailedState() {
        // Create a dummy file so file-exists preflight passes and a handle is returned.
        val source = File(tempDir, "dummy_src.mp4").apply { writeBytes(ByteArray(128) { 1 }) }
        val states = mutableListOf<CricketBroadcastExportState>()
        val handle = CricketBroadcastExporter.startBroadcastMp4Export(
            context = context,
            sourceUriString = Uri.fromFile(source).toString(),
            project = BroadcastProductionProject(matchId = "m_cancel")
        ) { states.add(it) }

        // Call cancel multiple times immediately; should never throw or emit duplicate terminal states.
        handle?.cancel()
        handle?.cancel()
        handle?.cancel()
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val terminalStates = states.filter {
            it is CricketBroadcastExportState.Succeeded || it is CricketBroadcastExportState.Failed
        }
        assertEquals("Must emit strictly one terminal state", 1, terminalStates.size)
        assertTrue(terminalStates.first() is CricketBroadcastExportState.Failed)
    }
}
