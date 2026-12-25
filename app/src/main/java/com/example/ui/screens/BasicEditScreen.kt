package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Difference
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import android.view.LayoutInflater
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.domain.engine.BasicEditHistoryManager
import com.example.domain.model.*
import com.example.domain.repository.RepositoryResult
import com.example.domain.repository.VisionCutRepository
import com.example.engine.ExportMaster
import com.example.engine.MediaUriManager
import com.example.engine.ProFilterPipeline
import com.example.ui.components.GallerySaveButton
import com.example.ui.components.GallerySaveButtonState
import com.example.ui.components.GallerySaveErrorDialog
import com.example.ui.components.GallerySaveSuccessDialog
import com.example.ui.components.basic_editor.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BasicEditScreen(
    videoUri: Uri?,
    videoFileName: String,
    onNavigateBack: () -> Unit,
    initialProjectId: String? = null,
    repository: VisionCutRepository? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val repo = remember(repository, context) { repository ?: VisionCutRepository(context) }

    val requestedProjectId = initialProjectId?.trim()?.takeIf { it.isNotEmpty() }
    var activeProjectId by remember(requestedProjectId) {
        mutableStateOf(requestedProjectId ?: "basic_${UUID.randomUUID().toString().take(12)}")
    }
    var baselineSavedTimestampMs by remember(requestedProjectId) { mutableLongStateOf(0L) }

    // Default source clip setup
    val initialClip = remember(requestedProjectId, videoUri, videoFileName) {
        BasicClipModel(
            id = "clip_1",
            mediaUri = if (requestedProjectId != null) "" else (videoUri?.toString() ?: ""),
            title = videoFileName.ifBlank { "Sample Video" },
            sourceDurationMs = 12000L,
            trimStartMs = 0L,
            trimEndMs = 12000L,
            timelineStartMs = 0L,
            width = 1920,
            height = 1080
        )
    }

    // Project & History State
    var project by remember(requestedProjectId) {
        mutableStateOf(
            BasicTimelineProject(
                id = activeProjectId,
                name = if (requestedProjectId != null) {
                    "Untitled Basic Edit"
                } else {
                    videoFileName.substringBeforeLast(".").ifBlank { "New Edit Project" }
                },
                videoClips = if (requestedProjectId != null) emptyList() else listOf(initialClip),
                audioClips = emptyList(),
                textLayers = emptyList(),
                stickerLayers = emptyList(),
                currentPlayheadMs = 0L
            )
        )
    }

    val historyManager = remember(requestedProjectId) {
        BasicEditHistoryManager().apply { recordState(project) }
    }
    var canUndo by remember(requestedProjectId) { mutableStateOf(false) }
    var canRedo by remember(requestedProjectId) { mutableStateOf(false) }

    fun updateProjectState(newProject: BasicTimelineProject) {
        project = newProject
        historyManager.recordState(newProject)
        canUndo = historyManager.canUndo()
        canRedo = historyManager.canRedo()
    }

    // Active Selection & Active Tool
    var selectedClipId by remember(requestedProjectId) {
        mutableStateOf<String?>(if (requestedProjectId != null) null else initialClip.id)
    }
    var selectedTextId by remember(requestedProjectId) { mutableStateOf<String?>(null) }
    var selectedStickerId by remember(requestedProjectId) { mutableStateOf<String?>(null) }
    var activeTool by remember { mutableStateOf(BasicActiveTool.NONE) }

    // Playback State
    var isPlaying by remember { mutableStateOf(false) }
    var currentPlayheadMs by remember(requestedProjectId) { mutableLongStateOf(0L) }
    var timelineZoom by remember(requestedProjectId) { mutableFloatStateOf(1.0f) }

    // Persistence, Recovery, Media Relink & Error State
    var isProjectLoading by remember(requestedProjectId) { mutableStateOf(requestedProjectId != null) }
    var isRecoveryCheckFinished by remember(requestedProjectId) { mutableStateOf(false) }
    var allowAutoSave by remember(requestedProjectId) { mutableStateOf(requestedProjectId == null) }
    var loadErrorMessage by remember(requestedProjectId) { mutableStateOf<String?>(null) }
    var autosaveErrorMessage by remember(requestedProjectId) { mutableStateOf<String?>(null) }
    var corruptDraftMessage by remember(requestedProjectId) { mutableStateOf<String?>(null) }
    var corruptDraftRowId by remember(requestedProjectId) { mutableStateOf<String?>(null) }
    var pendingRecoveryDraft by remember(requestedProjectId) { mutableStateOf<RecoverableBasicEditorDraft?>(null) }
    var showDiscardDraftConfirm by remember { mutableStateOf(false) }
    var showUnsavedExitDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameInput by remember { mutableStateOf("") }
    var missingMediaMessage by remember(requestedProjectId) { mutableStateOf<String?>(null) }
    var showMissingMediaDialog by remember { mutableStateOf(false) }
    var isManualSaving by remember { mutableStateOf(false) }

    // Export State
    var gallerySaveState by remember { mutableStateOf(GallerySaveButtonState.IDLE) }
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var exportStatusText by remember { mutableStateOf("") }
    var exportedSuccessDialog by remember { mutableStateOf(false) }
    var savedGalleryUri by remember { mutableStateOf<Uri?>(null) }
    var savedFileSizeBytes by remember { mutableLongStateOf(0L) }
    var savedDisplayName by remember { mutableStateOf("") }
    var exportErrorText by remember { mutableStateOf<String?>(null) }
    var showExportErrorDialog by remember { mutableStateOf(false) }

    val selectedClip = project.videoClips.find { it.id == selectedClipId } ?: project.videoClips.firstOrNull()
    val activeClipMediaUriString = selectedClip?.mediaUri?.takeIf { it.isNotBlank() }
        ?: project.videoClips.firstOrNull()?.mediaUri?.takeIf { it.isNotBlank() }
        ?: videoUri?.toString().orEmpty()

    fun syncSelectedClip(targetProject: BasicTimelineProject) {
        if (targetProject.videoClips.none { it.id == selectedClipId }) {
            selectedClipId = targetProject.videoClips.firstOrNull()?.id
        }
    }

    fun captureAutosaveState(): BasicEditorAutosaveState {
        return BasicEditorAutosaveState(
            schemaVersion = BasicEditorAutosaveState.CURRENT_BASIC_SCHEMA_VERSION,
            project = project.copy(
                id = activeProjectId,
                currentPlayheadMs = currentPlayheadMs
            ),
            selectedClipId = selectedClipId,
            selectedTextId = selectedTextId,
            selectedStickerId = selectedStickerId,
            timelineZoom = timelineZoom
        )
    }

    fun normalizeComparableState(state: BasicEditorAutosaveState): BasicEditorAutosaveState {
        return state.copy(
            project = state.project.copy(
                currentPlayheadMs = 0L,
                lastModifiedMs = 0L
            )
        )
    }

    fun hasActiveEdits(target: BasicTimelineProject): Boolean {
        if (target.audioClips.isNotEmpty() || target.textLayers.isNotEmpty() || target.stickerLayers.isNotEmpty()) {
            return true
        }
        if (target.videoClips.size > 1) return true
        val clip = target.videoClips.firstOrNull() ?: return false
        return clip.trimStartMs > 0L ||
            clip.trimEndMs < clip.sourceDurationMs ||
            clip.speed != 1.0f ||
            !clip.keepPitch ||
            clip.volume != 1.0f ||
            clip.isMuted ||
            clip.fadeInDurationMs > 0L ||
            clip.fadeOutDurationMs > 0L ||
            clip.rotationDegrees != 0 ||
            clip.flipHorizontal ||
            clip.flipVertical ||
            clip.cropPreset != CropAspectRatioPreset.ORIGINAL ||
            clip.cropRect != CropNormalizedRect() ||
            clip.filterPreset != BasicFilterPreset.ORIGINAL ||
            clip.filterIntensity != 1.0f ||
            !clip.adjustments.isDefault ||
            clip.transitionIn != BasicTransitionType.NONE ||
            clip.effects.any { it.isEnabled }
    }

    var lastSavedComparableState by remember(requestedProjectId) {
        mutableStateOf(normalizeComparableState(captureAutosaveState()))
    }
    var lastAutosavedComparableState by remember(requestedProjectId) {
        mutableStateOf<BasicEditorAutosaveState?>(null)
    }

    val currentComparableState = normalizeComparableState(
        BasicEditorAutosaveState(
            schemaVersion = BasicEditorAutosaveState.CURRENT_BASIC_SCHEMA_VERSION,
            project = project.copy(id = activeProjectId),
            selectedClipId = selectedClipId,
            selectedTextId = selectedTextId,
            selectedStickerId = selectedStickerId,
            timelineZoom = timelineZoom
        )
    )
    val hasUnsavedChanges = allowAutoSave &&
        !isProjectLoading &&
        isRecoveryCheckFinished &&
        pendingRecoveryDraft == null &&
        currentComparableState != lastSavedComparableState

    fun applyLoadedState(
        loaded: BasicEditorAutosaveState,
        markAsSavedBaseline: Boolean,
        savedTimestampMs: Long
    ) {
        val loadedProject = loaded.project.copy(id = loaded.project.id.ifBlank { activeProjectId })
        activeProjectId = loadedProject.id
        project = loadedProject
        selectedClipId = loaded.selectedClipId?.takeIf { id -> loadedProject.videoClips.any { it.id == id } }
            ?: loadedProject.videoClips.firstOrNull()?.id
        selectedTextId = loaded.selectedTextId?.takeIf { id -> loadedProject.textLayers.any { it.id == id } }
        selectedStickerId = loaded.selectedStickerId?.takeIf { id -> loadedProject.stickerLayers.any { it.id == id } }
        timelineZoom = loaded.timelineZoom.coerceIn(0.5f, 2.5f)
        currentPlayheadMs = loadedProject.currentPlayheadMs.coerceAtLeast(0L)
        historyManager.clear()
        historyManager.recordState(loadedProject)
        canUndo = false
        canRedo = false
        val normalized = normalizeComparableState(
            BasicEditorAutosaveState(
                schemaVersion = BasicEditorAutosaveState.CURRENT_BASIC_SCHEMA_VERSION,
                project = loadedProject,
                selectedClipId = selectedClipId,
                selectedTextId = selectedTextId,
                selectedStickerId = selectedStickerId,
                timelineZoom = timelineZoom
            )
        )
        if (markAsSavedBaseline) {
            baselineSavedTimestampMs = savedTimestampMs
            lastSavedComparableState = normalized
            lastAutosavedComparableState = null
        } else {
            baselineSavedTimestampMs = savedTimestampMs
            lastAutosavedComparableState = normalized
        }
    }

    suspend fun performManualSave(navigateBackAfterSave: Boolean = false): Boolean {
        if (isManualSaving || !allowAutoSave || isProjectLoading) return false
        isManualSaving = true
        val snapshot = captureAutosaveState()
        val result = repo.saveBasicEditorUserProject(snapshot)
        isManualSaving = false
        return when (result) {
            is RepositoryResult.Success -> {
                baselineSavedTimestampMs = result.data.lastModifiedMs
                lastSavedComparableState = normalizeComparableState(snapshot)
                lastAutosavedComparableState = null
                autosaveErrorMessage = null
                snackbarHostState.showSnackbar("Basic Edit project saved")
                if (navigateBackAfterSave) {
                    onNavigateBack()
                }
                true
            }
            is RepositoryResult.Error -> {
                autosaveErrorMessage = result.message
                snackbarHostState.showSnackbar(result.message)
                false
            }
        }
    }

    fun handleBackAction() {
        if (hasUnsavedChanges) {
            showUnsavedExitDialog = true
        } else {
            onNavigateBack()
        }
    }

    BackHandler {
        handleBackAction()
    }

    // Relink media picker preserving all edits & metadata
    val relinkMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { pickedUri: Uri? ->
        if (pickedUri != null) {
            coroutineScope.launch {
                val persisted = MediaUriManager.persistOrCopyMediaUri(context, pickedUri, "video")
                val effectiveUri = persisted.effectiveUri
                val meta = MediaUriManager.probeMediaMetadata(context, effectiveUri)
                val targetClipId = selectedClipId ?: project.videoClips.firstOrNull()?.id
                val updatedClips = if (project.videoClips.isEmpty()) {
                    listOf(
                        BasicClipModel(
                            id = "clip_1",
                            mediaUri = effectiveUri.toString(),
                            title = meta?.displayName ?: videoFileName.ifBlank { "Relinked Video" },
                            sourceDurationMs = meta?.durationMs?.takeIf { it > 0L } ?: 12000L,
                            trimStartMs = 0L,
                            trimEndMs = meta?.durationMs?.takeIf { it > 0L } ?: 12000L,
                            width = meta?.width?.takeIf { it > 0 } ?: 1920,
                            height = meta?.height?.takeIf { it > 0 } ?: 1080
                        )
                    )
                } else {
                    project.videoClips.map { clip ->
                        if (clip.id == targetClipId || clip.mediaUri == activeClipMediaUriString) {
                            clip.copy(
                                mediaUri = effectiveUri.toString(),
                                title = meta?.displayName?.ifBlank { clip.title } ?: clip.title,
                                width = meta?.width?.takeIf { it > 0 } ?: clip.width,
                                height = meta?.height?.takeIf { it > 0 } ?: clip.height
                            )
                        } else clip
                    }
                }
                updateProjectState(project.copy(videoClips = updatedClips))
                selectedClipId = selectedClipId ?: updatedClips.firstOrNull()?.id
                missingMediaMessage = null
                showMissingMediaDialog = false
                snackbarHostState.showSnackbar("Media relinked with edits preserved")
            }
        }
    }

    // 1. Load saved project & check crash recovery
    LaunchedEffect(requestedProjectId) {
        isProjectLoading = requestedProjectId != null
        loadErrorMessage = null
        corruptDraftMessage = null
        corruptDraftRowId = null
        pendingRecoveryDraft = null

        when (
            val loadRes = repo.getBasicEditorProjectState(
                projectId = requestedProjectId,
                excludeNewProjectId = if (requestedProjectId == null) activeProjectId else null
            )
        ) {
            is RepositoryResult.Error -> {
                if (requestedProjectId != null) {
                    loadErrorMessage = loadRes.message
                    allowAutoSave = false
                } else {
                    autosaveErrorMessage = loadRes.message
                }
            }
            is RepositoryResult.Success -> {
                val payload = loadRes.data
                if (payload.savedState != null) {
                    applyLoadedState(
                        loaded = payload.savedState,
                        markAsSavedBaseline = true,
                        savedTimestampMs = payload.savedLastModifiedMs
                    )
                    allowAutoSave = true
                } else if (requestedProjectId != null && (payload.recoverableDraft != null || payload.corruptDraftMessage != null)) {
                    activeProjectId = requestedProjectId
                    allowAutoSave = payload.corruptDraftMessage == null
                }

                if (payload.corruptDraftMessage != null) {
                    corruptDraftMessage = payload.corruptDraftMessage
                    corruptDraftRowId = payload.corruptDraftRowId
                }
                if (payload.recoverableDraft != null) {
                    pendingRecoveryDraft = payload.recoverableDraft
                }
            }
        }
        isProjectLoading = false
        isRecoveryCheckFinished = true
    }

    // 2. Keep clip media metadata in sync & validate URI readability WITHOUT overwriting loaded/recovered edits
    LaunchedEffect(activeClipMediaUriString, isProjectLoading, isRecoveryCheckFinished, pendingRecoveryDraft) {
        if (isProjectLoading || !isRecoveryCheckFinished || pendingRecoveryDraft != null) return@LaunchedEffect
        if (project.videoClips.isEmpty()) return@LaunchedEffect

        val uriString = activeClipMediaUriString
        if (uriString.isBlank()) {
            missingMediaMessage = "Video file missing or unselected. Relink to continue editing preview."
            return@LaunchedEffect
        }

        val validation = MediaUriManager.validateMediaUri(context, uriString)
        if (!validation.isAccessible) {
            missingMediaMessage = validation.message
            return@LaunchedEffect
        }

        missingMediaMessage = null
        val parsedUri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return@LaunchedEffect
        val metadata = MediaUriManager.probeMediaMetadata(context, parsedUri)
        val first = project.videoClips.firstOrNull() ?: return@LaunchedEffect
        val isUntrimmedDefault = first.sourceDurationMs == 12000L && first.trimStartMs == 0L && first.trimEndMs == 12000L
        val shouldUpdateMeta = metadata != null && first.mediaUri == uriString &&
            ((metadata.durationMs > 0L && isUntrimmedDefault) ||
                (metadata.width > 0 && metadata.height > 0 && first.width == 1920 && first.height == 1080))
        if (shouldUpdateMeta && metadata != null) {
            val updated = project.videoClips.mapIndexed { idx, clip ->
                if (idx == 0) {
                    val realDuration = metadata.durationMs.takeIf { it > 0L }
                    val realWidth = metadata.width.takeIf { it > 0 } ?: clip.width
                    val realHeight = metadata.height.takeIf { it > 0 } ?: clip.height
                    clip.copy(
                        sourceDurationMs = realDuration ?: clip.sourceDurationMs,
                        trimEndMs = if (realDuration != null && isUntrimmedDefault) realDuration else clip.trimEndMs,
                        width = realWidth,
                        height = realHeight
                    )
                } else clip
            }
            val wasClean = !hasUnsavedChanges
            project = project.copy(videoClips = updated)
            if (wasClean) {
                lastSavedComparableState = normalizeComparableState(captureAutosaveState())
            }
        }
    }

    // 3. Project-scoped debounced autosave
    LaunchedEffect(
        allowAutoSave,
        isProjectLoading,
        isRecoveryCheckFinished,
        pendingRecoveryDraft,
        currentComparableState
    ) {
        if (!allowAutoSave || isProjectLoading || !isRecoveryCheckFinished || pendingRecoveryDraft != null) {
            return@LaunchedEffect
        }
        if (currentComparableState == lastSavedComparableState) return@LaunchedEffect
        if (currentComparableState == lastAutosavedComparableState) return@LaunchedEffect
        if (project.videoClips.isEmpty() && project.audioClips.isEmpty() && project.textLayers.isEmpty() && project.stickerLayers.isEmpty()) {
            return@LaunchedEffect
        }

        delay(1200L)
        val snapshot = captureAutosaveState()
        val normSnap = normalizeComparableState(snapshot)
        when (val saveRes = repo.saveBasicEditorAutoDraft(snapshot, baselineSavedTimestampMs)) {
            is RepositoryResult.Success -> {
                lastAutosavedComparableState = normSnap
                autosaveErrorMessage = null
            }
            is RepositoryResult.Error -> {
                autosaveErrorMessage = saveRes.message
                Log.w("BasicEditScreen", "Basic Editor autosave failed: ${saveRes.message}", saveRes.cause)
            }
        }
    }

    // 4. Lifecycle ON_STOP flush
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP &&
                allowAutoSave &&
                !isProjectLoading &&
                isRecoveryCheckFinished &&
                pendingRecoveryDraft == null &&
                hasUnsavedChanges
            ) {
                val snapshot = captureAutosaveState()
                val normSnap = normalizeComparableState(snapshot)
                coroutineScope.launch {
                    when (val saveRes = repo.saveBasicEditorAutoDraft(snapshot, baselineSavedTimestampMs)) {
                        is RepositoryResult.Success -> {
                            lastAutosavedComparableState = normSnap
                            autosaveErrorMessage = null
                        }
                        is RepositoryResult.Error -> {
                            autosaveErrorMessage = saveRes.message
                            Log.w("BasicEditScreen", "ON_STOP flush failed: ${saveRes.message}", saveRes.cause)
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Honest Gallery export trigger: validates real media URI and never claims edits were encoded
    fun triggerSaveToGallery() {
        if (isExporting || gallerySaveState == GallerySaveButtonState.SAVING) return
        val uriString = activeClipMediaUriString
        if (uriString.isBlank()) {
            gallerySaveState = GallerySaveButtonState.FAILURE
            exportErrorText = "Export failed: no accessible source video is linked to this project. Relink a video before exporting."
            showExportErrorDialog = true
            return
        }

        isExporting = true
        gallerySaveState = GallerySaveButtonState.SAVING
        exportProgress = 0.05f
        exportStatusText = "Validating source video..."
        savedGalleryUri = null
        exportErrorText = null
        showExportErrorDialog = false

        coroutineScope.launch {
            val validation = MediaUriManager.validateMediaUri(context, uriString)
            if (!validation.isAccessible) {
                isExporting = false
                gallerySaveState = GallerySaveButtonState.FAILURE
                exportErrorText = "Export failed: ${validation.message}. Relink the video before exporting."
                showExportErrorDialog = true
                missingMediaMessage = validation.message
                return@launch
            }

            if (hasActiveEdits(project)) {
                isExporting = false
                gallerySaveState = GallerySaveButtonState.FAILURE
                exportErrorText = "Basic Editor does not yet encode trims, filters, text, stickers, or FX into a rendered MP4. Use the Save Project button to preserve all edits safely."
                showExportErrorDialog = true
                return@launch
            }

            val exportMaster = ExportMaster.getInstance(context)
            val result = exportMaster.exportAndSaveToGallery(
                projectTitle = project.name,
                inputUriString = uriString,
                resolution = "Source Copy",
                framerate = "Original",
                codec = "Original Stream",
                filterName = "Original"
            ) { progress, status ->
                exportProgress = progress
                exportStatusText = status
            }

            isExporting = false
            if (result.success && result.contentUri != null) {
                gallerySaveState = GallerySaveButtonState.SUCCESS
                savedGalleryUri = result.contentUri
                savedFileSizeBytes = result.fileSizeBytes
                savedDisplayName = result.displayName
                exportedSuccessDialog = true
                snackbarHostState.showSnackbar("Original source copy saved to Gallery")
            } else {
                gallerySaveState = GallerySaveButtonState.FAILURE
                val err = result.errorMessage ?: "Export failed unexpectedly"
                exportErrorText = err
                showExportErrorDialog = true
                snackbarHostState.showSnackbar("Save failed: $err")
            }
        }
    }

    // ExoPlayer initialization & reactive URI binding
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.release()
        }
    }

    LaunchedEffect(activeClipMediaUriString, missingMediaMessage) {
        if (activeClipMediaUriString.isNotBlank() && missingMediaMessage == null) {
            runCatching {
                val mediaItem = MediaItem.fromUri(Uri.parse(activeClipMediaUriString))
                exoPlayer.setMediaItem(mediaItem)
                exoPlayer.prepare()
            }
        } else {
            runCatching { exoPlayer.clearMediaItems() }
        }
    }

    // Playhead ticker coroutine
    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            val currentPos = exoPlayer.currentPosition
            currentPlayheadMs = currentPos
            if (currentPos >= project.totalDurationMs) {
                isPlaying = false
                exoPlayer.pause()
                exoPlayer.seekTo(0)
                currentPlayheadMs = 0L
            }
            delay(33L)
        }
    }

    // Update player parameters when selected clip audio/speed changes
    LaunchedEffect(selectedClip?.speed, selectedClip?.volume, selectedClip?.isMuted) {
        selectedClip?.let { clip ->
            exoPlayer.playbackParameters = PlaybackParameters(clip.speed, if (clip.keepPitch) 1.0f else clip.speed)
            exoPlayer.volume = if (clip.isMuted) 0f else clip.volume
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            // Dark Obsidian Top App Bar + Save to Gallery Strip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .background(ObsidianBackground)
                    .border(1.dp, GlassBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = { handleBackAction() },
                            modifier = Modifier.testTag("basic_editor_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    renameInput = project.name
                                    showRenameDialog = true
                                }
                                .testTag("basic_title_edit_trigger")
                        ) {
                            Text(
                                text = project.name,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (hasUnsavedChanges) "Unsaved changes • Basic Toolkit" else "Basic Editing Toolkit",
                                color = if (hasUnsavedChanges) RadiantPink else ElectricBlue,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }

                    // Header Action Buttons
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                val undone = historyManager.undo(project)
                                if (undone != null) {
                                    project = undone
                                    syncSelectedClip(undone)
                                    canUndo = historyManager.canUndo()
                                    canRedo = historyManager.canRedo()
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Action undone") }
                                }
                            },
                            enabled = canUndo,
                            modifier = Modifier.testTag("top_bar_undo")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo",
                                tint = if (canUndo) ElectricBlue else TextMuted.copy(alpha = 0.3f)
                            )
                        }

                        IconButton(
                            onClick = {
                                val redone = historyManager.redo(project)
                                if (redone != null) {
                                    project = redone
                                    syncSelectedClip(redone)
                                    canUndo = historyManager.canUndo()
                                    canRedo = historyManager.canRedo()
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Action redone") }
                                }
                            },
                            enabled = canRedo,
                            modifier = Modifier.testTag("top_bar_redo")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Redo",
                                tint = if (canRedo) RadiantPink else TextMuted.copy(alpha = 0.3f)
                            )
                        }

                        IconButton(
                            onClick = {
                                activeTool = if (activeTool == BasicActiveTool.INSPECTOR) BasicActiveTool.NONE else BasicActiveTool.INSPECTOR
                            },
                            modifier = Modifier.testTag("top_bar_inspector")
                        ) {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = "Clip Details",
                                tint = if (activeTool == BasicActiveTool.INSPECTOR) ElectricBlue else TextSecondary
                            )
                        }

                        IconButton(
                            onClick = { coroutineScope.launch { performManualSave(navigateBackAfterSave = false) } },
                            enabled = allowAutoSave && !isProjectLoading && !isManualSaving,
                            modifier = Modifier.testTag("basic_save_project_button")
                        ) {
                            Icon(
                                Icons.Default.Save,
                                contentDescription = "Save Project",
                                tint = if (allowAutoSave && !isProjectLoading) ElectricBlue else TextMuted.copy(alpha = 0.35f)
                            )
                        }
                    }
                }

                // Compact Save to Gallery Action Strip (never hides editor tools)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CharcoalSurface.copy(alpha = 0.85f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val activeFxCount = selectedClip?.effects?.count { it.isEnabled } ?: 0
                    Text(
                        text = "1080p • H.264 • ${if (activeFxCount > 0) "$activeFxCount Pro FX" else (selectedClip?.filterPreset?.displayName ?: "Original")}",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    GallerySaveButton(
                        state = gallerySaveState,
                        progress = exportProgress,
                        onClick = { triggerSaveToGallery() },
                        testTag = "basic_save_to_gallery_button"
                    )
                }
            }
        },
        containerColor = ObsidianBackground,
        modifier = modifier.fillMaxSize()
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (loadErrorMessage != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RadiantPink.copy(alpha = 0.2f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("basic_load_error_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = RadiantPink, modifier = Modifier.size(18.dp))
                    Text(
                        text = loadErrorMessage ?: "Unable to load project",
                        color = TextPrimary,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (autosaveErrorMessage != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RadiantPink.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("basic_autosave_error_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = RadiantPink, modifier = Modifier.size(16.dp))
                    Text(
                        text = autosaveErrorMessage ?: "Autosave error",
                        color = TextPrimary,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { coroutineScope.launch { performManualSave(navigateBackAfterSave = false) } }) {
                        Text("Retry", color = ElectricBlue, fontSize = 11.sp)
                    }
                    IconButton(onClick = { autosaveErrorMessage = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss autosave error", tint = TextMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }
            if (corruptDraftMessage != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF4A3400))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("basic_corrupt_draft_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFFFB300), modifier = Modifier.size(16.dp))
                    Text(
                        text = corruptDraftMessage ?: "Corrupted draft detected",
                        color = Color.White,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                    val badId = corruptDraftRowId
                    if (badId != null) {
                        TextButton(
                            onClick = {
                                corruptDraftMessage = null
                                corruptDraftRowId = null
                                coroutineScope.launch { repo.discardAutoDraft(badId) }
                            }
                        ) {
                            Text("Remove Draft", color = Color(0xFFFFB300), fontSize = 11.sp)
                        }
                    }
                }
            }
            if (missingMediaMessage != null && !isProjectLoading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CharcoalSurfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("basic_missing_media_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = RadiantPink, modifier = Modifier.size(16.dp))
                    Text(
                        text = missingMediaMessage ?: "Video missing or inaccessible",
                        color = TextPrimary,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    TextButton(
                        onClick = { relinkMediaLauncher.launch(arrayOf("video/*")) },
                        modifier = Modifier.testTag("basic_relink_media_button")
                    ) {
                        Text("Relink", color = ElectricBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            // 1. TOP: VIDEO PREVIEW CANVAS (TextureView keeps Compose clipping & z-order intact)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color.Black)
                    .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                    .clipToBounds(),
                contentAlignment = Alignment.Center
            ) {
                // Video Surface with Transformations & 50 Pro Effects
                selectedClip?.let { clip ->
                    val timeInClipMs = (currentPlayheadMs - clip.timelineStartMs).coerceAtLeast(0L)
                    val evaluatedEffects = remember(clip.effects, timeInClipMs) {
                        ProFilterPipeline.evaluateEffectStack(clip.effects, timeInClipMs, clip.sourceDurationMs)
                    }

                    val colorMatrix = remember(clip.filterPreset, clip.filterIntensity, clip.adjustments, evaluatedEffects.colorMatrix) {
                        val basicMat = buildBasicColorMatrix(clip.filterPreset, clip.filterIntensity, clip.adjustments)
                        val proMat = evaluatedEffects.colorMatrix
                        if (basicMat != null && proMat != null) {
                            multiplyColorMatrices4x5(basicMat, proMat)
                        } else basicMat ?: proMat
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                            .graphicsLayer {
                                rotationZ = clip.rotationDegrees.toFloat() + evaluatedEffects.rotationZ
                                scaleX = (if (clip.flipHorizontal) -1f else 1f) * evaluatedEffects.scaleX
                                scaleY = (if (clip.flipVertical) -1f else 1f) * evaluatedEffects.scaleY
                                translationX = evaluatedEffects.translationX
                                translationY = evaluatedEffects.translationY
                                alpha = evaluatedEffects.alpha
                            }
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                (LayoutInflater.from(ctx).inflate(R.layout.texture_player_view, null) as PlayerView).apply {
                                    player = exoPlayer
                                    useController = false
                                }
                            },
                            update = { view ->
                                if (view.player !== exoPlayer) {
                                    view.player = exoPlayer
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("video_player_surface")
                        )

                        // Real-time Color Filter & Pro Grade Overlay
                        if (colorMatrix != null) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawRect(
                                    color = Color.Transparent,
                                    colorFilter = ColorFilter.colorMatrix(ColorMatrix(colorMatrix))
                                )
                            }
                        }

                        // Real-time Pro Effects Canvas Overlays (VHS, Glitch, Scanlines, Light Leaks, Halftone, etc.)
                        if (evaluatedEffects.activeOverlays.isNotEmpty()) {
                            ProEffectsCanvasOverlay(
                                overlays = evaluatedEffects.activeOverlays,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // Crop Preset Frame Overlay
                    if (clip.cropPreset != CropAspectRatioPreset.ORIGINAL) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .border(1.5.dp, ElectricBlue.copy(alpha = 0.6f))
                        )
                    }
                }

                // Active Text Layers Overlay
                project.textLayers.filter { currentPlayheadMs in it.startTimeMs..it.endTimeMs }.forEach { textLayer ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset {
                                IntOffset(
                                    x = ((textLayer.positionX - 0.5f) * 400).toInt(),
                                    y = ((textLayer.positionY - 0.5f) * 400).toInt()
                                )
                            }
                            .graphicsLayer {
                                scaleX = textLayer.scale
                                scaleY = textLayer.scale
                                rotationZ = textLayer.rotation
                                alpha = textLayer.opacity
                            }
                            .clip(RoundedCornerShape(textLayer.bgRadiusDp.dp))
                            .background(
                                if (textLayer.hasBackground) parseHexColor(textLayer.bgColorHex) else Color.Transparent
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .clickable {
                                selectedTextId = textLayer.id
                                activeTool = BasicActiveTool.TEXT
                            }
                    ) {
                        Text(
                            text = textLayer.text,
                            color = parseHexColor(textLayer.textColorHex),
                            fontSize = textLayer.fontSizeSp.sp,
                            fontWeight = if (textLayer.fontFamily == "Bold") FontWeight.Bold else FontWeight.Normal,
                            textAlign = when (textLayer.alignment) {
                                BasicTextAlignment.LEFT -> TextAlign.Left
                                BasicTextAlignment.CENTER -> TextAlign.Center
                                BasicTextAlignment.RIGHT -> TextAlign.Right
                            }
                        )
                    }
                }

                // Active Sticker Layers Overlay
                project.stickerLayers.filter { currentPlayheadMs in it.startTimeMs..it.endTimeMs }.forEach { sticker ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset {
                                IntOffset(
                                    x = ((sticker.positionX - 0.5f) * 350).toInt(),
                                    y = ((sticker.positionY - 0.5f) * 350).toInt()
                                )
                            }
                            .graphicsLayer {
                                scaleX = sticker.scale
                                scaleY = sticker.scale
                                rotationZ = sticker.rotation
                                alpha = sticker.opacity
                            }
                            .clickable {
                                selectedStickerId = sticker.id
                                activeTool = BasicActiveTool.STICKER
                            }
                    ) {
                        Text(
                            text = sticker.content,
                            fontSize = 36.sp
                        )
                    }
                }

                // Transport Overlay (Playhead timer + Play/Pause button)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Timecode
                    Text(
                        text = "${formatTimeMs(currentPlayheadMs)} / ${formatTimeMs(project.totalDurationMs)}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    // Controls
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(
                            onClick = {
                                val newPos = (currentPlayheadMs - 1000L).coerceAtLeast(0L)
                                exoPlayer.seekTo(newPos)
                                currentPlayheadMs = newPos
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.FastRewind, contentDescription = "-1s", tint = Color.White, modifier = Modifier.size(18.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(ElectricBlue)
                                .clickable {
                                    if (isPlaying) {
                                        exoPlayer.pause()
                                        isPlaying = false
                                    } else {
                                        exoPlayer.play()
                                        isPlaying = true
                                    }
                                }
                                .testTag("play_pause_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.Black,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val newPos = (currentPlayheadMs + 1000L).coerceAtMost(project.totalDurationMs)
                                exoPlayer.seekTo(newPos)
                                currentPlayheadMs = newPos
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.FastForward, contentDescription = "+1s", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Quick Zoom Controls
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { timelineZoom = (timelineZoom - 0.25f).coerceAtLeast(0.5f) },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = TextMuted, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = { timelineZoom = (timelineZoom + 0.25f).coerceAtMost(2.5f) },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = TextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Export Progress Banner
            if (isExporting) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CharcoalSurface)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(exportStatusText, color = ElectricBlue, fontSize = 11.sp)
                        Text("${(exportProgress * 100).toInt()}%", color = RadiantPink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { exportProgress },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        color = ElectricBlue,
                        trackColor = CharcoalSurfaceVariant
                    )
                }
            }

            // 2. MIDDLE: MULTI-TRACK TIMELINE (Always visible)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp)
                    .background(CharcoalSurface)
                    .border(1.dp, GlassBorder)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Time Ruler
                    TimeRuler(
                        totalDurationMs = project.totalDurationMs,
                        zoom = timelineZoom,
                        currentPlayheadMs = currentPlayheadMs,
                        onSeek = { seekMs ->
                            currentPlayheadMs = seekMs
                            exoPlayer.seekTo(seekMs)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                    )

                    // Multi-track Container
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 4.dp)
                    ) {
                        val pxPerSec = 50.dp * timelineZoom
                        val timelineWidthDp = (project.totalDurationMs / 1000f) * pxPerSec.value

                        Column(
                            modifier = Modifier
                                .width(timelineWidthDp.coerceAtLeast(360f).dp)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Track 1: Video Clips Track
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .background(CharcoalSurfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                project.videoClips.forEach { clip ->
                                    val isSelected = clip.id == selectedClipId
                                    val clipWidthDp = (clip.trimmedDurationMs / 1000f) * pxPerSec.value

                                    Box(
                                        modifier = Modifier
                                            .width(clipWidthDp.coerceAtLeast(48f).dp)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (isSelected) ElectricBlue.copy(alpha = 0.35f) else NeonIndigo.copy(alpha = 0.25f)
                                            )
                                            .border(
                                                if (isSelected) 2.dp else 1.dp,
                                                if (isSelected) ElectricBlue else GlassBorder,
                                                RoundedCornerShape(6.dp)
                                            )
                                            .clickable {
                                                selectedClipId = clip.id
                                            }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = clip.title,
                                                color = if (isSelected) ElectricBlue else TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                maxLines = 1
                                            )
                                            if (clip.speed != 1.0f) {
                                                Text("${clip.speed}x", color = RadiantPink, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }

                            // Track 2: Audio Track
                            if (project.audioClips.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(24.dp)
                                        .background(CharcoalSurfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = RadiantPink, modifier = Modifier.size(12.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Audio Track: 100%", color = TextSecondary, fontSize = 10.sp)
                                }
                            }

                            // Track 3: Text Layers
                            if (project.textLayers.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(26.dp)
                                        .background(CharcoalSurfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    project.textLayers.forEach { textLayer ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(NeonIndigo)
                                                .clickable {
                                                    selectedTextId = textLayer.id
                                                    activeTool = BasicActiveTool.TEXT
                                                }
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text("T: ${textLayer.text.take(10)}", color = Color.White, fontSize = 9.sp)
                                        }
                                    }
                                }
                            }

                            // Track 4: Sticker Layers
                            if (project.stickerLayers.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(26.dp)
                                        .background(CharcoalSurfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    project.stickerLayers.forEach { sticker ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(RadiantPink)
                                                .clickable {
                                                    selectedStickerId = sticker.id
                                                    activeTool = BasicActiveTool.STICKER
                                                }
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text("★ ${sticker.content.take(6)}", color = Color.White, fontSize = 9.sp)
                                        }
                                    }
                                }
                            }
                        }

                        // Playhead Vertical Line Indicator
                        val playheadFraction = (currentPlayheadMs.toFloat() / project.totalDurationMs.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        val playheadOffsetDp = playheadFraction * timelineWidthDp

                        Box(
                            modifier = Modifier
                                .offset(x = playheadOffsetDp.dp)
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(ElectricBlue)
                        )
                    }
                }
            }

            // 3. BOTTOM: ACTIVE TOOL PANEL (scrollable, above toolbar) + ALWAYS-VISIBLE TOOLBAR
            if (activeTool != BasicActiveTool.NONE) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .background(CharcoalSurface)
                        .border(1.dp, GlassBorder)
                        .then(
                            if (activeTool == BasicActiveTool.EFFECTS) Modifier
                            else Modifier.verticalScroll(rememberScrollState())
                        )
                ) {
                    when (activeTool) {
                    BasicActiveTool.TRIM -> {
                        selectedClip?.let { clip ->
                            BasicTrimTool(
                                clip = clip,
                                onApplyTrim = { startMs, endMs ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(trimStartMs = startMs, trimEndMs = endMs) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Trim applied non-destructively") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE },
                                onSeekPreview = { previewMs ->
                                    exoPlayer.seekTo(previewMs)
                                    currentPlayheadMs = previewMs
                                }
                            )
                        }
                    }

                    BasicActiveTool.SPLIT -> {
                        selectedClip?.let { clip ->
                            BasicSplitTool(
                                clip = clip,
                                currentPlayheadMs = currentPlayheadMs,
                                onSplitConfirmed = { partA, partB ->
                                    val updatedClips = mutableListOf<BasicClipModel>()
                                    project.videoClips.forEach { item ->
                                        if (item.id == clip.id) {
                                            updatedClips.add(partA)
                                            updatedClips.add(partB)
                                        } else {
                                            updatedClips.add(item)
                                        }
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    selectedClipId = partB.id
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Clip split into two independent parts") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.CROP -> {
                        selectedClip?.let { clip ->
                            BasicCropTool(
                                clip = clip,
                                onApplyCrop = { preset, rect ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(cropPreset = preset, cropRect = rect) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Crop preset applied: ${preset.label}") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.ROTATE -> {
                        selectedClip?.let { clip ->
                            BasicRotateFlipTool(
                                clip = clip,
                                onApplyRotateFlip = { deg, flipH, flipV ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(rotationDegrees = deg, flipHorizontal = flipH, flipVertical = flipV) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Transform updated ($deg°)") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.SPEED -> {
                        selectedClip?.let { clip ->
                            BasicSpeedTool(
                                clip = clip,
                                onApplySpeed = { speed, keepPitch ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(speed = speed, keepPitch = keepPitch) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Speed set to ${speed}x") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.AUDIO -> {
                        selectedClip?.let { clip ->
                            BasicAudioTool(
                                clip = clip,
                                onApplyAudio = { volume, isMuted, fadeInMs, fadeOutMs ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(
                                            volume = volume,
                                            isMuted = isMuted,
                                            fadeInDurationMs = fadeInMs,
                                            fadeOutDurationMs = fadeOutMs
                                        ) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Audio properties saved") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.FILTER -> {
                        selectedClip?.let { clip ->
                            BasicFilterTool(
                                clip = clip,
                                onApplyFilter = { preset, intensity ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(filterPreset = preset, filterIntensity = intensity) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Filter applied: ${preset.displayName}") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.ADJUST -> {
                        selectedClip?.let { clip ->
                            BasicAdjustTool(
                                clip = clip,
                                onApplyAdjustments = { adjustments ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(adjustments = adjustments) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Color adjustments saved") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.EFFECTS -> {
                        selectedClip?.let { clip ->
                            BasicEffectsTool(
                                clip = clip,
                                onApplyEffects = { effectsList ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(effects = effectsList) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Updated ${effectsList.size} Pro effects") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.TEXT -> {
                        val layerToEdit = project.textLayers.find { it.id == selectedTextId }
                        BasicTextTool(
                            existingLayer = layerToEdit,
                            currentPlayheadMs = currentPlayheadMs,
                            totalTimelineDurationMs = project.totalDurationMs,
                            onSaveTextLayer = { newLayer ->
                                val updatedLayers = project.textLayers.filter { it.id != newLayer.id } + newLayer
                                updateProjectState(project.copy(textLayers = updatedLayers))
                                activeTool = BasicActiveTool.NONE
                                coroutineScope.launch { snackbarHostState.showSnackbar("Text layer added to timeline") }
                            },
                            onCancel = { activeTool = BasicActiveTool.NONE }
                        )
                    }

                    BasicActiveTool.STICKER -> {
                        val stickerToEdit = project.stickerLayers.find { it.id == selectedStickerId }
                        BasicStickerTool(
                            existingSticker = stickerToEdit,
                            currentPlayheadMs = currentPlayheadMs,
                            totalTimelineDurationMs = project.totalDurationMs,
                            onSaveStickerLayer = { newSticker ->
                                val updatedStickers = project.stickerLayers.filter { it.id != newSticker.id } + newSticker
                                updateProjectState(project.copy(stickerLayers = updatedStickers))
                                activeTool = BasicActiveTool.NONE
                                coroutineScope.launch { snackbarHostState.showSnackbar("Sticker added to timeline") }
                            },
                            onCancel = { activeTool = BasicActiveTool.NONE }
                        )
                    }

                    BasicActiveTool.TRANSITION -> {
                        selectedClip?.let { clip ->
                            BasicTransitionTool(
                                clip = clip,
                                onApplyTransition = { type, durMs ->
                                    val updatedClips = project.videoClips.map {
                                        if (it.id == clip.id) it.copy(transitionIn = type, transitionInDurationMs = durMs) else it
                                    }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Transition applied: ${type.displayName}") }
                                },
                                onCancel = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.INSPECTOR -> {
                        selectedClip?.let { clip ->
                            BasicClipInspector(
                                clip = clip,
                                onEditClip = { activeTool = BasicActiveTool.TRIM },
                                onDuplicateClip = {
                                    val duplicate = clip.copy(
                                        id = UUID.randomUUID().toString().take(8),
                                        title = "${clip.title} (Copy)",
                                        timelineStartMs = clip.timelineStartMs + clip.trimmedDurationMs
                                    )
                                    val updatedClips = project.videoClips + duplicate
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Clip duplicated") }
                                },
                                onDeleteClip = {
                                    if (project.videoClips.size > 1) {
                                        val updatedClips = project.videoClips.filter { it.id != clip.id }
                                        updateProjectState(project.copy(videoClips = updatedClips))
                                        selectedClipId = updatedClips.first().id
                                        activeTool = BasicActiveTool.NONE
                                        coroutineScope.launch { snackbarHostState.showSnackbar("Clip removed from timeline (Non-destructive)") }
                                    } else {
                                        coroutineScope.launch { snackbarHostState.showSnackbar("Cannot delete the only remaining clip") }
                                    }
                                },
                                onResetClipEdits = {
                                    val reset = clip.copy(
                                        trimStartMs = 0L,
                                        trimEndMs = clip.sourceDurationMs,
                                        speed = 1.0f,
                                        keepPitch = true,
                                        volume = 1.0f,
                                        isMuted = false,
                                        fadeInDurationMs = 0L,
                                        fadeOutDurationMs = 0L,
                                        rotationDegrees = 0,
                                        flipHorizontal = false,
                                        flipVertical = false,
                                        cropPreset = CropAspectRatioPreset.ORIGINAL,
                                        cropRect = CropNormalizedRect(),
                                        filterPreset = BasicFilterPreset.ORIGINAL,
                                        filterIntensity = 1.0f,
                                        adjustments = BasicAdjustments(),
                                        transitionIn = BasicTransitionType.NONE,
                                        effects = emptyList()
                                    )
                                    val updatedClips = project.videoClips.map { if (it.id == clip.id) reset else it }
                                    updateProjectState(project.copy(videoClips = updatedClips))
                                    activeTool = BasicActiveTool.NONE
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Non-destructive edits reset") }
                                },
                                onClose = { activeTool = BasicActiveTool.NONE }
                            )
                        }
                    }

                    BasicActiveTool.NONE -> Unit
                }
                }
            }

            // Always-visible bottom Basic Editing Toolbar (never hidden when a tool is open)
            BasicEditorToolbar(
                activeTool = activeTool,
                canUndo = canUndo,
                canRedo = canRedo,
                onSelectTool = { tool ->
                    activeTool = if (activeTool == tool) BasicActiveTool.NONE else tool
                },
                onQuickSplit = {
                    activeTool = if (activeTool == BasicActiveTool.SPLIT) BasicActiveTool.NONE else BasicActiveTool.SPLIT
                },
                onQuickDuplicate = {
                    selectedClip?.let { clip ->
                        val duplicate = clip.copy(
                            id = UUID.randomUUID().toString().take(8),
                            title = "${clip.title} (Copy)",
                            timelineStartMs = clip.timelineStartMs + clip.trimmedDurationMs
                        )
                        val updatedClips = project.videoClips + duplicate
                        updateProjectState(project.copy(videoClips = updatedClips))
                        coroutineScope.launch { snackbarHostState.showSnackbar("Duplicated '${clip.title}'") }
                    }
                },
                onQuickDelete = {
                    selectedClip?.let { clip ->
                        if (project.videoClips.size > 1) {
                            val updatedClips = project.videoClips.filter { it.id != clip.id }
                            updateProjectState(project.copy(videoClips = updatedClips))
                            selectedClipId = updatedClips.first().id
                            coroutineScope.launch { snackbarHostState.showSnackbar("Clip deleted (Undo available)") }
                        } else {
                            coroutineScope.launch { snackbarHostState.showSnackbar("Cannot delete the only video clip") }
                        }
                    }
                },
                onQuickToggleMute = {
                    selectedClip?.let { clip ->
                        val updatedClips = project.videoClips.map {
                            if (it.id == clip.id) it.copy(isMuted = !it.isMuted) else it
                        }
                        updateProjectState(project.copy(videoClips = updatedClips))
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(if (!clip.isMuted) "Muted clip" else "Unmuted clip")
                        }
                    }
                },
                onQuickFlip = {
                    selectedClip?.let { clip ->
                        val updatedClips = project.videoClips.map {
                            if (it.id == clip.id) it.copy(flipHorizontal = !it.flipHorizontal) else it
                        }
                        updateProjectState(project.copy(videoClips = updatedClips))
                    }
                },
                onUndo = {
                    val undone = historyManager.undo(project)
                    if (undone != null) {
                        project = undone
                        syncSelectedClip(undone)
                        canUndo = historyManager.canUndo()
                        canRedo = historyManager.canRedo()
                    }
                },
                onRedo = {
                    val redone = historyManager.redo(project)
                    if (redone != null) {
                        project = redone
                        syncSelectedClip(redone)
                        canUndo = historyManager.canUndo()
                        canRedo = historyManager.canRedo()
                    }
                }
            )
        }
    }

    // Shared verified Gallery Save Success Dialog (Open Video, Share, Done)
    if (exportedSuccessDialog && savedGalleryUri != null) {
        GallerySaveSuccessDialog(
            contentUri = savedGalleryUri!!,
            fileSizeBytes = savedFileSizeBytes,
            displayName = savedDisplayName,
            onDismiss = { exportedSuccessDialog = false }
        )
    }

    // Shared Gallery Save Error Dialog (Real error reason + Retry)
    if (showExportErrorDialog && exportErrorText != null) {
        GallerySaveErrorDialog(
            errorMessage = exportErrorText ?: "Unknown error",
            onRetry = { triggerSaveToGallery() },
            onDismiss = { showExportErrorDialog = false }
        )
    }

    // Rename Project Dialog
    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .padding(horizontal = 24.dp),
            containerColor = CharcoalSurface,
            title = { Text("Rename Basic Edit", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    label = { Text("Project Name", color = TextMuted) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = GlassBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("basic_rename_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = renameInput.trim()
                        if (trimmed.isNotBlank()) {
                            updateProjectState(project.copy(name = trimmed))
                        }
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) {
                    Text("Rename", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel", color = TextMuted)
                }
            }
        )
    }

    // Crash Recovery Dialog (Basic Editor)
    val pendingRecovery = pendingRecoveryDraft
    if (pendingRecovery != null) {
        AlertDialog(
            onDismissRequest = { /* Force explicit Restore or Discard */ },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .padding(horizontal = 24.dp)
                .testTag("basic_recovery_dialog"),
            containerColor = CharcoalSurface,
            title = {
                Text(
                    text = "Recover Unsaved Basic Edits?",
                    color = ElectricBlue,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "An autosaved draft for \"${pendingRecovery.state.project.name}\" (${pendingRecovery.state.project.videoClips.size} clip(s)) was found. Restore it or discard the temporary draft?",
                    color = TextMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val restoredState = pendingRecovery.state
                        applyLoadedState(
                            loaded = restoredState,
                            markAsSavedBaseline = false,
                            savedTimestampMs = pendingRecovery.savedProjectTimestampMs
                        )
                        pendingRecoveryDraft = null
                        allowAutoSave = true
                        coroutineScope.launch {
                            val clipUri = restoredState.project.videoClips.firstOrNull()?.mediaUri.orEmpty()
                            if (clipUri.isNotBlank()) {
                                val check = MediaUriManager.validateMediaUri(context, clipUri)
                                if (!check.isAccessible) {
                                    missingMediaMessage = check.message
                                    showMissingMediaDialog = true
                                }
                            }
                            snackbarHostState.showSnackbar("Recovered unsaved Basic Edits")
                        }
                    },
                    modifier = Modifier.testTag("basic_restore_draft_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) {
                    Text("Restore", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showDiscardDraftConfirm = true },
                    modifier = Modifier.testTag("basic_discard_draft_button")
                ) {
                    Text("Discard", color = RadiantPink)
                }
            }
        )
    }

    if (showDiscardDraftConfirm && pendingRecovery != null) {
        AlertDialog(
            onDismissRequest = { showDiscardDraftConfirm = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .widthIn(max = 400.dp)
                .padding(horizontal = 24.dp)
                .testTag("basic_discard_confirm_dialog"),
            containerColor = CharcoalSurface,
            title = {
                Text("Discard Recovery Draft?", color = RadiantPink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "Discarding deletes only the temporary autosave draft. Any saved Basic Edit project remains untouched.",
                    color = TextMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val rowId = pendingRecovery.draftRowId
                        showDiscardDraftConfirm = false
                        pendingRecoveryDraft = null
                        coroutineScope.launch {
                            when (val res = repo.discardAutoDraft(rowId)) {
                                is RepositoryResult.Error -> autosaveErrorMessage = res.message
                                is RepositoryResult.Success -> autosaveErrorMessage = null
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RadiantPink)
                ) {
                    Text("Confirm Discard", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDiscardDraftConfirm = false }) {
                    Text("Keep Draft", color = TextMuted)
                }
            }
        )
    }

    // Missing Media Dialog after recovery / failed validation
    if (showMissingMediaDialog && missingMediaMessage != null) {
        AlertDialog(
            onDismissRequest = { showMissingMediaDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .padding(horizontal = 24.dp)
                .testTag("basic_missing_media_dialog"),
            containerColor = CharcoalSurface,
            title = {
                Text("Video File Missing or Inaccessible", color = RadiantPink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "${missingMediaMessage}. Your recovered edits remain preserved — relink a video file to restore preview playback.",
                    color = TextMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = { relinkMediaLauncher.launch(arrayOf("video/*")) },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) {
                    Text("Relink Video", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showMissingMediaDialog = false }) {
                    Text("Keep Edits", color = TextMuted)
                }
            }
        )
    }

    // Unsaved Changes Exit Prompt
    if (showUnsavedExitDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedExitDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .padding(horizontal = 24.dp)
                .testTag("basic_unsaved_exit_dialog"),
            containerColor = CharcoalSurface,
            title = {
                Text("Save changes?", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "You have unsaved Basic Editor edits. Save your project before leaving, or discard only the temporary autosave draft?",
                    color = TextMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUnsavedExitDialog = false
                        coroutineScope.launch { performManualSave(navigateBackAfterSave = true) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                ) {
                    Text("Save", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    OutlinedButton(
                        onClick = {
                            showUnsavedExitDialog = false
                            val currentId = activeProjectId
                            coroutineScope.launch {
                                repo.discardAutoDraft(
                                    VisionCutRepository.autosaveDraftRowId(AutosaveEditorType.BASIC_EDITOR, currentId)
                                )
                                onNavigateBack()
                            }
                        }
                    ) {
                        Text("Don't Save", color = RadiantPink)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(onClick = { showUnsavedExitDialog = false }) {
                        Text("Cancel", color = TextMuted)
                    }
                }
            }
        )
    }
}

@Composable
private fun TimeRuler(
    totalDurationMs: Long,
    zoom: Float,
    currentPlayheadMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalSec = (totalDurationMs / 1000f).coerceAtLeast(1f)

    Box(
        modifier = modifier
            .background(ObsidianBackground)
            .pointerInput(totalDurationMs) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    val targetMs = (fraction * totalDurationMs).toLong()
                    onSeek(targetMs)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            val stepCount = 10
            for (i in 0..stepCount) {
                val x = (i.toFloat() / stepCount.toFloat()) * width
                drawLine(
                    color = Color.Gray.copy(alpha = 0.5f),
                    start = Offset(x, height * 0.4f),
                    end = Offset(x, height),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
    }
}

private fun buildBasicColorMatrix(
    filter: BasicFilterPreset,
    intensity: Float,
    adjustments: BasicAdjustments
): FloatArray? {
    if (filter == BasicFilterPreset.ORIGINAL && adjustments.isDefault) {
        return null
    }

    val b = adjustments.brightness
    val c = 1.0f + (adjustments.contrast / 100f)
    val s = 1.0f + (adjustments.saturation / 100f)
    val t = adjustments.temperature / 100f

    // Base identity with adjustments
    val matrix = floatArrayOf(
        c * (1f + t * 0.2f), 0f, 0f, 0f, b + (t * 10f),
        0f, c, 0f, 0f, b,
        0f, 0f, c * (1f - t * 0.2f), 0f, b - (t * 10f),
        0f, 0f, 0f, 1f, 0f
    )

    when (filter) {
        BasicFilterPreset.WARM -> {
            matrix[0] += 0.2f * intensity
            matrix[4] += 10f * intensity
            matrix[10] -= 0.1f * intensity
        }
        BasicFilterPreset.COOL -> {
            matrix[0] -= 0.1f * intensity
            matrix[10] += 0.25f * intensity
            matrix[14] += 12f * intensity
        }
        BasicFilterPreset.BRIGHT -> {
            matrix[4] += 25f * intensity
            matrix[9] += 25f * intensity
            matrix[14] += 25f * intensity
        }
        BasicFilterPreset.CONTRAST -> {
            matrix[0] *= (1f + 0.3f * intensity)
            matrix[6] *= (1f + 0.3f * intensity)
            matrix[12] *= (1f + 0.3f * intensity)
        }
        BasicFilterPreset.VINTAGE -> {
            matrix[0] += 0.15f * intensity
            matrix[6] += 0.05f * intensity
            matrix[12] -= 0.15f * intensity
            matrix[4] += 8f * intensity
        }
        BasicFilterPreset.BLACK_AND_WHITE -> {
            // Luminance monochrome
            val r = 0.299f * intensity
            val g = 0.587f * intensity
            val bl = 0.114f * intensity
            val inv = 1f - intensity
            return floatArrayOf(
                inv + r, g, bl, 0f, 0f,
                r, inv + g, bl, 0f, 0f,
                r, g, inv + bl, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        }
        BasicFilterPreset.FADE -> {
            matrix[4] += 15f * intensity
            matrix[9] += 15f * intensity
            matrix[14] += 15f * intensity
            matrix[0] *= (1f - 0.1f * intensity)
            matrix[6] *= (1f - 0.1f * intensity)
            matrix[12] *= (1f - 0.1f * intensity)
        }
        BasicFilterPreset.VIVID -> {
            matrix[0] *= (1f + 0.4f * intensity)
            matrix[6] *= (1f + 0.4f * intensity)
            matrix[12] *= (1f + 0.4f * intensity)
        }
        BasicFilterPreset.SOFT -> {
            matrix[4] += 10f * intensity
            matrix[9] += 8f * intensity
            matrix[14] += 12f * intensity
        }
        BasicFilterPreset.ORIGINAL -> {}
    }

    return matrix
}

private fun multiplyColorMatrices4x5(m1: FloatArray, m2: FloatArray): FloatArray {
    val result = FloatArray(20)
    for (row in 0..3) {
        for (col in 0..3) {
            var sum = 0f
            for (k in 0..3) {
                sum += m1[row * 5 + k] * m2[k * 5 + col]
            }
            result[row * 5 + col] = sum
        }
        result[row * 5 + 4] = m1[row * 5 + 4] + m2[row * 5 + 4]
    }
    return result
}

@Composable
private fun ProEffectsCanvasOverlay(
    overlays: List<ProOverlayEffect>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        for (overlay in overlays) {
            when (overlay) {
                is ProOverlayEffect.Scanlines -> {
                    val lineSpacing = (4.dp.toPx() / overlay.density).coerceAtLeast(2f)
                    var y = 0f
                    while (y < h) {
                        drawLine(
                            color = Color.Black.copy(alpha = overlay.alpha * 0.4f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx()
                        )
                        y += lineSpacing
                    }
                }
                is ProOverlayEffect.VhsNoise -> {
                    // Top / Bottom VHS Tracking Bars & Noise
                    val trackingY = ((overlay.trackingOffset / 100f) * h).coerceIn(0f, h)
                    drawRect(
                        color = Color.White.copy(alpha = overlay.alpha * 0.25f),
                        topLeft = Offset(0f, trackingY),
                        size = Size(w, 8.dp.toPx())
                    )
                    drawRect(
                        color = Color.Cyan.copy(alpha = overlay.alpha * 0.15f),
                        topLeft = Offset(0f, 0f),
                        size = Size(w, 4.dp.toPx())
                    )
                }
                is ProOverlayEffect.GlitchBands -> {
                    val sliceHeight = h / overlay.sliceCount.coerceAtLeast(1)
                    for (i in 0 until overlay.sliceCount) {
                        if ((i + (overlay.seed.toInt())) % 2 == 0) {
                            val offsetY = i * sliceHeight
                            drawRect(
                                color = if (i % 3 == 0) Color.Red.copy(alpha = overlay.intensity * 0.2f)
                                else Color.Cyan.copy(alpha = overlay.intensity * 0.2f),
                                topLeft = Offset(0f, offsetY),
                                size = Size(w, sliceHeight * 0.4f)
                            )
                        }
                    }
                }
                is ProOverlayEffect.LightLeak -> {
                    val gradient = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFF9800).copy(alpha = overlay.intensity * 0.45f),
                            Color(0xFFFF5722).copy(alpha = overlay.intensity * 0.25f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.85f, h * 0.15f),
                        radius = w * 0.7f
                    )
                    drawRect(brush = gradient)
                }
                is ProOverlayEffect.LensFlare -> {
                    val cx = overlay.positionX * w
                    val cy = overlay.positionY * h
                    // Horizontal anamorphic optical streak
                    drawLine(
                        color = Color(0xFF00E5FF).copy(alpha = overlay.intensity * 0.6f),
                        start = Offset(0f, cy),
                        end = Offset(w, cy),
                        strokeWidth = 3.dp.toPx()
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = overlay.intensity * 0.7f),
                        radius = 16.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }
                is ProOverlayEffect.HalftoneDots -> {
                    val step = (overlay.dotSize * 3f).coerceAtLeast(8f)
                    var x = step / 2f
                    while (x < w) {
                        var y = step / 2f
                        while (y < h) {
                            drawCircle(
                                color = Color.Black.copy(alpha = overlay.alpha * 0.22f),
                                radius = overlay.dotSize * 0.5f,
                                center = Offset(x, y)
                            )
                            y += step
                        }
                        x += step
                    }
                }
                is ProOverlayEffect.SketchGrain -> {
                    // Cross-hatch diagonal graphite lines
                    val step = 12.dp.toPx()
                    var x = 0f
                    while (x < w + h) {
                        drawLine(
                            color = Color(0xFF1E1E24).copy(alpha = overlay.alpha * 0.2f),
                            start = Offset(x, 0f),
                            end = Offset(x - h, h),
                            strokeWidth = 1.dp.toPx()
                        )
                        x += step
                    }
                }
                is ProOverlayEffect.Vignette -> {
                    val vignetteGradient = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = overlay.darkness)),
                        center = Offset(w / 2f, h / 2f),
                        radius = (w / 2f) / overlay.radius
                    )
                    drawRect(brush = vignetteGradient)
                }
                is ProOverlayEffect.DreamBloom -> {
                    val bloomBrush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = overlay.alpha * 0.35f),
                            Color(0xFFFFE0B2).copy(alpha = overlay.alpha * 0.15f),
                            Color.Transparent
                        ),
                        center = Offset(w / 2f, h / 2f),
                        radius = w * 0.6f * overlay.dispersion
                    )
                    drawRect(brush = bloomBrush)
                }
                is ProOverlayEffect.PixelGrid -> {
                    val sizePx = overlay.pixelSizeDp.dp.toPx()
                    var x = 0f
                    while (x < w) {
                        drawLine(
                            color = Color.Black.copy(alpha = overlay.alpha * 0.25f),
                            start = Offset(x, 0f),
                            end = Offset(x, h),
                            strokeWidth = 1f
                        )
                        x += sizePx
                    }
                    var y = 0f
                    while (y < h) {
                        drawLine(
                            color = Color.Black.copy(alpha = overlay.alpha * 0.25f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1f
                        )
                        y += sizePx
                    }
                }
                is ProOverlayEffect.MirrorReflection -> {
                    drawLine(
                        color = Color(0xFF00E5FF).copy(alpha = 0.4f),
                        start = Offset(w * overlay.splitPos, 0f),
                        end = Offset(w * overlay.splitPos, h),
                        strokeWidth = 1.5.dp.toPx()
                    )
                }
                is ProOverlayEffect.KaleidoscopeSymmetry -> {
                    for (i in 0 until overlay.segments) {
                        val angle = (i * (360f / overlay.segments) + overlay.rotation) * (Math.PI / 180f)
                        val ex = (w / 2f) + (cos(angle) * w).toFloat()
                        val ey = (h / 2f) + (sin(angle) * h).toFloat()
                        drawLine(
                            color = Color(0xFFEC4899).copy(alpha = 0.25f),
                            start = Offset(w / 2f, h / 2f),
                            end = Offset(ex, ey),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
            }
        }
    }
}

