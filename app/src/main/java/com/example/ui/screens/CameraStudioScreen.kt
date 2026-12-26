package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Display
import android.view.Surface
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.engine.CameraCapabilities
import com.example.engine.CameraCaptureMode
import com.example.engine.CameraFlashMode
import com.example.engine.CameraHardwareInventory
import com.example.engine.CameraLensFacing
import com.example.engine.CameraMediaSaveOutcome
import com.example.engine.CameraRecordingState
import com.example.engine.CameraStudioSupport
import com.example.engine.RealCameraController
import com.example.ui.components.GlassCard
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CharcoalSurfaceVariant
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.RadiantPink
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CameraStudioScreen(
    onNavigateBack: () -> Unit,
    onOpenPhotoInEditor: (Uri) -> Unit,
    onOpenVideoInEditor: (Uri, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val displayRotation = remember(context, view) {
        view.display?.rotation
            ?: context.getSystemService(DisplayManager::class.java)
                ?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
            ?: Surface.ROTATION_0
    }
    val displayRotationDegrees = when (displayRotation) {
        Surface.ROTATION_90 -> 90
        Surface.ROTATION_180 -> 180
        Surface.ROTATION_270 -> 270
        else -> 0
    }

    var hasCameraPerm by remember { mutableStateOf(CameraStudioSupport.hasCameraPermission(context)) }
    var hasAudioPerm by remember { mutableStateOf(CameraStudioSupport.hasRecordAudioPermission(context)) }
    var inventory by remember { mutableStateOf<CameraHardwareInventory>(CameraStudioSupport.inspectCameraInventory(context)) }

    var captureMode by remember { mutableStateOf(CameraCaptureMode.PHOTO) }
    var recordingState by remember { mutableStateOf(CameraRecordingState.IDLE) }
    var recordingElapsedSec by remember { mutableLongStateOf(0L) }
    var isPreviewReady by remember { mutableStateOf(false) }
    var isCapturingPhoto by remember { mutableStateOf(false) }
    var cameraErrorMessage by remember { mutableStateOf<String?>(null) }

    var activeCapabilities by remember {
        mutableStateOf(
            inventory.findBestForFacing(CameraLensFacing.BACK)
        )
    }
    var selectedCameraId by remember {
        mutableStateOf(activeCapabilities?.cameraId)
    }
    var flashMode by remember { mutableStateOf(CameraFlashMode.OFF) }
    var zoomRatio by remember { mutableFloatStateOf(1.0f) }
    var exposureStep by remember { mutableIntStateOf(0) }
    var showExposureControls by remember { mutableStateOf(false) }

    var focusIndicatorOffset by remember { mutableStateOf<Offset?>(null) }
    var lastCapturedPhoto by remember { mutableStateOf<CameraMediaSaveOutcome.PhotoSaved?>(null) }
    var lastCapturedVideo by remember { mutableStateOf<CameraMediaSaveOutcome.VideoSaved?>(null) }

    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

    val cameraController = remember(context) {
        RealCameraController(
            context = context,
            onCameraCapabilitiesChanged = { caps ->
                activeCapabilities = caps
                if (caps != null) {
                    zoomRatio = 1.0f.coerceIn(caps.minZoomRatio, caps.maxZoomRatio)
                    exposureStep = 0.coerceIn(caps.exposureRangeSteps.first, caps.exposureRangeSteps.last)
                }
            },
            onError = { err ->
                cameraErrorMessage = err
            },
            onPreviewReadyChanged = { ready ->
                isPreviewReady = ready
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPerm = results[Manifest.permission.CAMERA] == true || CameraStudioSupport.hasCameraPermission(context)
        hasAudioPerm = results[Manifest.permission.RECORD_AUDIO] == true || CameraStudioSupport.hasRecordAudioPermission(context)
        inventory = CameraStudioSupport.inspectCameraInventory(context)
        if (selectedCameraId == null) {
            val initialCam = inventory.findBestForFacing(CameraLensFacing.BACK)
            selectedCameraId = initialCam?.cameraId
            activeCapabilities = initialCam
        }
        val tv = textureViewRef
        val camId = selectedCameraId
        if (hasCameraPerm && tv != null && tv.isAvailable && camId != null) {
            cameraErrorMessage = null
            cameraController.openCamera(camId, tv, displayRotation)
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPerm) {
            permissionLauncher.launch(
                CameraStudioSupport.requiredPermissionsForMode(CameraCaptureMode.VIDEO).toTypedArray()
            )
        }
    }

    // Elapsed recording timer
    LaunchedEffect(recordingState) {
        if (recordingState == CameraRecordingState.RECORDING) {
            while (recordingState == CameraRecordingState.RECORDING) {
                delay(1000L)
                recordingElapsedSec += 1L
            }
        } else if (recordingState == CameraRecordingState.IDLE) {
            recordingElapsedSec = 0L
        }
    }

    // Hide focus ring after short visual confirmation
    LaunchedEffect(focusIndicatorOffset) {
        if (focusIndicatorOffset != null) {
            delay(1400L)
            focusIndicatorOffset = null
        }
    }

    // Open or reopen camera whenever permission, target cameraId, or TextureView availability changes
    LaunchedEffect(hasCameraPerm, selectedCameraId, textureViewRef?.isAvailable) {
        val tv = textureViewRef
        val camId = selectedCameraId
        if (hasCameraPerm && tv != null && tv.isAvailable && camId != null && recordingState == CameraRecordingState.IDLE) {
            cameraErrorMessage = null
            cameraController.openCamera(camId, tv, displayRotation)
        }
    }

    DisposableEffect(lifecycleOwner, cameraController) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    if (recordingState == CameraRecordingState.RECORDING || recordingState == CameraRecordingState.PAUSED) {
                        val stopRes = cameraController.stopVideoRecording(textureViewRef, reopenPreview = false)
                        recordingState = CameraRecordingState.IDLE
                        stopRes.getOrNull()?.let { recordedFile ->
                            scope.launch {
                                val saved = CameraStudioSupport.saveRecordedVideoToMediaStore(context, recordedFile)
                                if (saved is CameraMediaSaveOutcome.VideoSaved) {
                                    lastCapturedVideo = saved
                                }
                            }
                        }
                    }
                    cameraController.close()
                }
                Lifecycle.Event.ON_RESUME -> {
                    hasCameraPerm = CameraStudioSupport.hasCameraPermission(context)
                    hasAudioPerm = CameraStudioSupport.hasRecordAudioPermission(context)
                    inventory = CameraStudioSupport.inspectCameraInventory(context)
                    val tv = textureViewRef
                    val camId = selectedCameraId ?: inventory.findBestForFacing(CameraLensFacing.BACK)?.cameraId
                    if (selectedCameraId == null) selectedCameraId = camId
                    if (hasCameraPerm && tv != null && tv.isAvailable && camId != null) {
                        cameraController.openCamera(camId, tv, displayRotation)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            cameraController.close()
        }
    }

    fun handleNavigateBack() {
        if (recordingState == CameraRecordingState.RECORDING || recordingState == CameraRecordingState.PAUSED) {
            val res = cameraController.stopVideoRecording(textureViewRef, reopenPreview = false)
            recordingState = CameraRecordingState.IDLE
            res.getOrNull()?.delete()
        }
        cameraController.close()
        onNavigateBack()
    }

    BackHandler {
        handleNavigateBack()
    }

    fun triggerCapturePhoto() {
        if (isCapturingPhoto || !isPreviewReady) return
        isCapturingPhoto = true
        cameraController.captureStillPhoto(displayRotationDegrees) { result ->
            scope.launch {
                result.fold(
                    onSuccess = { bytes ->
                        when (val saveOutcome = CameraStudioSupport.saveCapturedPhotoToMediaStore(context, bytes)) {
                            is CameraMediaSaveOutcome.PhotoSaved -> {
                                lastCapturedPhoto = saveOutcome
                                lastCapturedVideo = null
                                Toast.makeText(context, "Photo saved to Pictures/StoryForge!", Toast.LENGTH_SHORT).show()
                            }
                            is CameraMediaSaveOutcome.Failed -> {
                                Toast.makeText(context, saveOutcome.message, Toast.LENGTH_LONG).show()
                            }
                            else -> Unit
                        }
                    },
                    onFailure = { err ->
                        Toast.makeText(context, "Capture failed: ${err.localizedMessage ?: "Camera error"}", Toast.LENGTH_LONG).show()
                    }
                )
                isCapturingPhoto = false
            }
        }
    }

    fun toggleVideoRecording() {
        val tv = textureViewRef ?: return
        if (recordingState == CameraRecordingState.IDLE) {
            cameraController.startVideoRecording(
                textureView = tv,
                displayRotationDegrees = displayRotationDegrees,
                includeAudio = hasAudioPerm
            ) { result ->
                scope.launch {
                    result.fold(
                        onSuccess = {
                            recordingElapsedSec = 0L
                            recordingState = CameraRecordingState.RECORDING
                            lastCapturedPhoto = null
                            lastCapturedVideo = null
                        },
                        onFailure = { err ->
                            recordingState = CameraRecordingState.IDLE
                            Toast.makeText(context, "Could not start recording: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                        }
                    )
                }
            }
        } else if (recordingState == CameraRecordingState.RECORDING || recordingState == CameraRecordingState.PAUSED) {
            recordingState = CameraRecordingState.FINALIZING
            val stopResult = cameraController.stopVideoRecording(tv, reopenPreview = true)
            scope.launch {
                stopResult.fold(
                    onSuccess = { recordedFile ->
                        when (val outcome = CameraStudioSupport.saveRecordedVideoToMediaStore(context, recordedFile)) {
                            is CameraMediaSaveOutcome.VideoSaved -> {
                                lastCapturedVideo = outcome
                                Toast.makeText(context, "Video saved to Movies/StoryForge!", Toast.LENGTH_SHORT).show()
                            }
                            is CameraMediaSaveOutcome.Failed -> {
                                Toast.makeText(context, outcome.message, Toast.LENGTH_LONG).show()
                            }
                            else -> Unit
                        }
                    },
                    onFailure = { err ->
                        Toast.makeText(context, "Stop recording failed: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
                )
                recordingState = CameraRecordingState.IDLE
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Black,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                !hasCameraPerm -> {
                    CameraPermissionRequiredView(
                        onRequestPermission = {
                            permissionLauncher.launch(
                                CameraStudioSupport.requiredPermissionsForMode(CameraCaptureMode.VIDEO).toTypedArray()
                            )
                        },
                        onOpenSettings = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(intent)
                        },
                        onBack = ::handleNavigateBack
                    )
                }

                !inventory.hasAnyCamera -> {
                    CameraUnavailableView(
                        title = "No Camera Hardware Detected",
                        message = "This device does not expose an available front or rear camera through Android Camera2.",
                        onRetry = {
                            inventory = CameraStudioSupport.inspectCameraInventory(context)
                            selectedCameraId = inventory.findBestForFacing(CameraLensFacing.BACK)?.cameraId
                        },
                        onBack = ::handleNavigateBack
                    )
                }

                else -> {
                    // Live Camera2 Viewfinder
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(isPreviewReady) {
                                detectTapGestures { offset ->
                                    if (isPreviewReady && size.width > 0 && size.height > 0) {
                                        focusIndicatorOffset = offset
                                        cameraController.triggerTapToFocus(
                                            normalizedX = offset.x / size.width.toFloat(),
                                            normalizedY = offset.y / size.height.toFloat()
                                        )
                                    }
                                }
                            }
                    ) {
                        val density = LocalDensity.current

                        AndroidView(
                            factory = { ctx ->
                                TextureView(ctx).apply {
                                    textureViewRef = this
                                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                        override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                                            val targetCam = selectedCameraId ?: inventory.findBestForFacing(CameraLensFacing.BACK)?.cameraId
                                            if (selectedCameraId == null) selectedCameraId = targetCam
                                            if (targetCam != null && hasCameraPerm) {
                                                cameraController.openCamera(targetCam, this@apply, displayRotation)
                                            }
                                        }

                                        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                                            val tv = this@apply
                                            activeCapabilities?.previewSizes?.let { sizes ->
                                                val chosen = CameraStudioSupport.chooseOptimalSize(sizes, width, height)
                                                cameraController.configureTextureTransform(tv, chosen, displayRotation)
                                            }
                                        }

                                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                                            cameraController.close()
                                            return true
                                        }

                                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("camera_texture_view")
                        )

                        // Tap-to-focus visual ring
                        val focusPos = focusIndicatorOffset
                        if (focusPos != null) {
                            val halfPx = with(density) { 28.dp.roundToPx() }
                            Box(
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            x = focusPos.x.roundToInt() - halfPx,
                                            y = focusPos.y.roundToInt() - halfPx
                                        )
                                    }
                                    .size(56.dp)
                                    .border(2.dp, Color(0xFFFFD700), CircleShape)
                            )
                        }

                        // Error banner if hardware failed
                        if (cameraErrorMessage != null) {
                            Surface(
                                color = RadiantPink.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .widthIn(max = 320.dp)
                                    .padding(16.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = cameraErrorMessage ?: "Camera unavailable",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = {
                                            val tv = textureViewRef
                                            val id = selectedCameraId ?: inventory.findBestForFacing(CameraLensFacing.BACK)?.cameraId
                                            if (tv != null && tv.isAvailable && id != null) {
                                                cameraErrorMessage = null
                                                cameraController.openCamera(id, tv, displayRotation)
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                                    ) {
                                        Text("Retry Camera", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        // Top Controls Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                                    )
                                )
                                .statusBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = ::handleNavigateBack,
                                modifier = Modifier
                                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                                    .testTag("camera_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White
                                )
                            }

                            if (recordingState == CameraRecordingState.RECORDING || recordingState == CameraRecordingState.PAUSED) {
                                Surface(
                                    color = Color(0xFFD50000).copy(alpha = 0.88f),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    val mins = recordingElapsedSec / 60L
                                    val secs = recordingElapsedSec % 60L
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (recordingState == CameraRecordingState.RECORDING) Color.White else Color.Yellow)
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%s %02d:%02d", if (recordingState == CameraRecordingState.PAUSED) "PAUSED" else "REC", mins, secs),
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    val lensLabel = when (activeCapabilities?.facing) {
                                        CameraLensFacing.FRONT -> "FRONT CAM"
                                        CameraLensFacing.EXTERNAL -> "EXT CAM"
                                        else -> "REAR CAM"
                                    }
                                    Text(
                                        text = "StoryForge Camera • $lensLabel",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                // Exposure button
                                IconButton(
                                    onClick = { showExposureControls = !showExposureControls },
                                    modifier = Modifier
                                        .background(
                                            if (showExposureControls) ElectricBlue.copy(alpha = 0.5f) else Color.Black.copy(alpha = 0.45f),
                                            CircleShape
                                        )
                                        .testTag("camera_exposure_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Exposure,
                                        contentDescription = "Exposure",
                                        tint = Color.White
                                    )
                                }

                                // Flash toggle (enabled only when camera supports flash)
                                val hasFlash = activeCapabilities?.hasFlash == true
                                IconButton(
                                    enabled = hasFlash,
                                    onClick = {
                                        val nextMode = when (flashMode) {
                                            CameraFlashMode.OFF -> CameraFlashMode.AUTO
                                            CameraFlashMode.AUTO -> CameraFlashMode.ON
                                            CameraFlashMode.ON -> CameraFlashMode.TORCH
                                            CameraFlashMode.TORCH -> CameraFlashMode.OFF
                                        }
                                        flashMode = nextMode
                                        cameraController.updateFlashMode(nextMode)
                                    },
                                    modifier = Modifier
                                        .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                                        .testTag("camera_flash_btn")
                                ) {
                                    val flashIcon = when (flashMode) {
                                        CameraFlashMode.OFF -> Icons.Default.FlashOff
                                        CameraFlashMode.AUTO -> Icons.Default.FlashAuto
                                        CameraFlashMode.ON -> Icons.Default.FlashOn
                                        CameraFlashMode.TORCH -> Icons.Default.Highlight
                                    }
                                    Icon(
                                        imageVector = flashIcon,
                                        contentDescription = "Flash: ${flashMode.label}",
                                        tint = if (!hasFlash) TextMuted else if (flashMode == CameraFlashMode.OFF) Color.White else Color(0xFFFFD700)
                                    )
                                }
                            }
                        }

                        // Audio Warning Pill in Video Mode if Mic Permission Denied
                        if (captureMode == CameraCaptureMode.VIDEO && !hasAudioPerm) {
                            Surface(
                                onClick = {
                                    permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                                },
                                color = CharcoalSurface.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(14.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, RadiantPink),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding()
                                    .padding(top = 64.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.MicOff, contentDescription = null, tint = RadiantPink, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Mic off — Tap to enable audio recording",
                                        color = TextPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        // Bottom Controls Cluster
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f), Color.Black)
                                    )
                                )
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Captured Item Edit Handoff Card
                            val capturedPhoto = lastCapturedPhoto
                            val capturedVideo = lastCapturedVideo
                            AnimatedVisibility(
                                visible = (capturedPhoto != null || capturedVideo != null) && recordingState == CameraRecordingState.IDLE,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                GlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 12.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    backgroundColor = CharcoalSurface.copy(alpha = 0.92f),
                                    borderColor = ElectricBlue.copy(alpha = 0.7f),
                                    borderWidth = 1.dp
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = Color(0xFF00E676),
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(
                                                    text = if (capturedPhoto != null) "Photo Saved to Gallery" else "Video Saved to Gallery",
                                                    color = TextPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = capturedPhoto?.displayName ?: capturedVideo?.displayName.orEmpty(),
                                                    color = TextMuted,
                                                    fontSize = 10.sp,
                                                    maxLines = 1
                                                )
                                            }
                                        }

                                        Button(
                                            onClick = {
                                                if (capturedPhoto != null) {
                                                    cameraController.close()
                                                    onOpenPhotoInEditor(capturedPhoto.contentUri)
                                                } else if (capturedVideo != null) {
                                                    cameraController.close()
                                                    onOpenVideoInEditor(capturedVideo.contentUri, capturedVideo.displayName)
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.White),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier.testTag("camera_edit_captured_btn")
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (capturedPhoto != null) "Edit Photo" else "Edit Video",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            // Exposure Slider when toggled
                            val caps = activeCapabilities
                            if (showExposureControls && caps != null && caps.exposureRangeSteps.last > caps.exposureRangeSteps.first) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "EV %+.1f", exposureStep * caps.exposureStepEv),
                                        color = Color(0xFFFFD700),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(56.dp)
                                    )
                                    Slider(
                                        value = exposureStep.toFloat(),
                                        onValueChange = { stepF ->
                                            val step = stepF.roundToInt()
                                            exposureStep = step
                                            cameraController.updateExposure(step)
                                        },
                                        valueRange = caps.exposureRangeSteps.first.toFloat()..caps.exposureRangeSteps.last.toFloat(),
                                        colors = SliderDefaults.colors(
                                            thumbColor = Color(0xFFFFD700),
                                            activeTrackColor = Color(0xFFFFD700)
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }

                            // Zoom Ratio Pills & Fine Slider
                            if (caps != null && caps.maxZoomRatio > caps.minZoomRatio) {
                                val zoomStops = remember(caps.minZoomRatio, caps.maxZoomRatio) {
                                    listOf(1.0f, 1.5f, 2.0f, 3.0f, 5.0f)
                                        .filter { it >= caps.minZoomRatio && it <= caps.maxZoomRatio }
                                        .ifEmpty { listOf(caps.minZoomRatio) }
                                }
                                Row(
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    zoomStops.forEach { stop ->
                                        val isClose = kotlin.math.abs(zoomRatio - stop) < 0.15f
                                        Surface(
                                            onClick = {
                                                zoomRatio = stop
                                                cameraController.updateZoom(stop)
                                            },
                                            shape = CircleShape,
                                            color = if (isClose) ElectricBlue else Color.Black.copy(alpha = 0.55f),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isClose) ElectricBlue else GlassBorder
                                            )
                                        ) {
                                            Text(
                                                text = String.format(Locale.US, "%.1fx", stop),
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Mode Switcher (Photo vs Video)
                            if (recordingState == CameraRecordingState.IDLE) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(bottom = 14.dp)
                                ) {
                                    listOf(
                                        CameraCaptureMode.PHOTO to "PHOTO",
                                        CameraCaptureMode.VIDEO to "VIDEO"
                                    ).forEach { (mode, label) ->
                                        val selected = captureMode == mode
                                        Surface(
                                            onClick = { captureMode = mode },
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (selected) ElectricBlue.copy(alpha = 0.28f) else Color.Transparent,
                                            border = if (selected) androidx.compose.foundation.BorderStroke(1.dp, ElectricBlue) else null,
                                            modifier = Modifier.testTag("camera_mode_${mode.name.lowercase()}")
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (selected) Color.White else TextMuted,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Primary Shutter + Lens Switch + Pause/Resume Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Left: Pause/Resume during video OR Open Gallery shortcut when idle
                                if (recordingState == CameraRecordingState.RECORDING || recordingState == CameraRecordingState.PAUSED) {
                                    IconButton(
                                        onClick = {
                                            if (recordingState == CameraRecordingState.RECORDING) {
                                                if (cameraController.pauseVideoRecording()) {
                                                    recordingState = CameraRecordingState.PAUSED
                                                }
                                            } else {
                                                if (cameraController.resumeVideoRecording()) {
                                                    recordingState = CameraRecordingState.RECORDING
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .background(CharcoalSurfaceVariant, CircleShape)
                                            .testTag("camera_pause_resume_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (recordingState == CameraRecordingState.RECORDING) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = if (recordingState == CameraRecordingState.RECORDING) "Pause Recording" else "Resume Recording",
                                            tint = Color.White
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = {
                                            try {
                                                val galleryIntent = Intent(Intent.ACTION_VIEW).apply {
                                                    type = if (captureMode == CameraCaptureMode.PHOTO) "image/*" else "video/*"
                                                }
                                                context.startActivity(galleryIntent)
                                            } catch (_: Exception) {
                                                Toast.makeText(context, "Open Photos app to browse StoryForge captures", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier
                                            .background(CharcoalSurfaceVariant, CircleShape)
                                            .testTag("camera_gallery_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PhotoLibrary,
                                            contentDescription = "Open Gallery",
                                            tint = Color.White
                                        )
                                    }
                                }

                                // Center Shutter Button
                                val isRecordingOrPaused = recordingState == CameraRecordingState.RECORDING || recordingState == CameraRecordingState.PAUSED
                                Box(
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = 4.dp,
                                            color = if (captureMode == CameraCaptureMode.VIDEO) RadiantPink else Color.White,
                                            shape = CircleShape
                                        )
                                        .clickable(enabled = isPreviewReady && !isCapturingPhoto && recordingState != CameraRecordingState.FINALIZING) {
                                            if (captureMode == CameraCaptureMode.PHOTO) {
                                                triggerCapturePhoto()
                                            } else {
                                                toggleVideoRecording()
                                            }
                                        }
                                        .testTag("camera_shutter_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        isCapturingPhoto || recordingState == CameraRecordingState.FINALIZING -> {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 3.dp,
                                                modifier = Modifier.size(32.dp)
                                            )
                                        }
                                        captureMode == CameraCaptureMode.PHOTO -> {
                                            Box(
                                                modifier = Modifier
                                                    .size(58.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White)
                                            )
                                        }
                                        isRecordingOrPaused -> {
                                            Icon(
                                                imageVector = Icons.Default.Stop,
                                                contentDescription = "Stop Recording",
                                                tint = RadiantPink,
                                                modifier = Modifier.size(34.dp)
                                            )
                                        }
                                        else -> {
                                            Box(
                                                modifier = Modifier
                                                    .size(56.dp)
                                                    .clip(CircleShape)
                                                    .background(RadiantPink)
                                            )
                                        }
                                    }
                                }

                                // Right: Front / Back Camera Switcher
                                IconButton(
                                    enabled = inventory.canSwitchLens && recordingState == CameraRecordingState.IDLE,
                                    onClick = {
                                        val nextCam = inventory.nextCameraAfter(selectedCameraId)
                                        if (nextCam != null && nextCam.cameraId != selectedCameraId) {
                                            selectedCameraId = nextCam.cameraId
                                            activeCapabilities = nextCam
                                        }
                                    },
                                    modifier = Modifier
                                        .background(CharcoalSurfaceVariant, CircleShape)
                                        .testTag("camera_switch_lens_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Cameraswitch,
                                        contentDescription = "Switch Front/Back Camera",
                                        tint = if (inventory.canSwitchLens && recordingState == CameraRecordingState.IDLE) Color.White else TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraPermissionRequiredView(
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(ElectricBlue.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.CameraAlt,
                contentDescription = null,
                tint = ElectricBlue,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Camera Permission Required",
            color = TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "StoryForge needs access to your device camera and microphone to capture real photos and videos directly into the editor.",
            color = TextSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onRequestPermission,
            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.White),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 320.dp)
                .height(48.dp)
                .testTag("camera_grant_permission_btn")
        ) {
            Text("Grant Camera Access", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onOpenSettings,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 320.dp)
                .height(48.dp)
        ) {
            Icon(Icons.Default.Settings, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Open App Settings", color = TextPrimary)
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onBack,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 320.dp)
                .height(48.dp)
        ) {
            Text("Go Back", color = TextMuted)
        }
    }
}

@Composable
private fun CameraUnavailableView(
    title: String,
    message: String,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Videocam,
            contentDescription = null,
            tint = RadiantPink,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            color = TextSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.White),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 280.dp)
                .height(48.dp)
        ) {
            Text("Recheck Camera", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onBack,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 280.dp)
                .height(48.dp)
        ) {
            Text("Go Back", color = TextPrimary)
        }
    }
}
