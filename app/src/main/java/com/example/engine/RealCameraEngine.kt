package com.example.engine

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.MeteringRectangle
import android.media.ImageReader
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import android.util.Log
import android.util.Range
import android.util.Size
import android.view.Surface
import android.view.TextureView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private const val CAMERA_TAG = "RealCameraEngine"
internal const val PICTURES_RELATIVE_PATH = "Pictures/StoryForge/"

enum class CameraLensFacing {
    BACK,
    FRONT,
    EXTERNAL
}

enum class CameraCaptureMode {
    PHOTO,
    VIDEO
}

enum class CameraFlashMode(val label: String) {
    OFF("Off"),
    AUTO("Auto"),
    ON("On"),
    TORCH("Torch")
}

enum class CameraRecordingState {
    IDLE,
    RECORDING,
    PAUSED,
    FINALIZING
}

data class CameraCapabilities(
    val cameraId: String,
    val facing: CameraLensFacing,
    val sensorOrientationDegrees: Int,
    val hasFlash: Boolean,
    val maxZoomRatio: Float,
    val minZoomRatio: Float = 1.0f,
    val exposureRangeSteps: IntRange = 0..0,
    val exposureStepEv: Float = 0.33f,
    val previewSizes: List<Size> = emptyList(),
    val photoSizes: List<Size> = emptyList()
)

data class CameraHardwareInventory(
    val cameras: List<CameraCapabilities>
) {
    val hasAnyCamera: Boolean get() = cameras.isNotEmpty()
    val hasFrontCamera: Boolean get() = cameras.any { it.facing == CameraLensFacing.FRONT }
    val hasBackCamera: Boolean get() = cameras.any { it.facing == CameraLensFacing.BACK }
    val canSwitchLens: Boolean get() = cameras.size >= 2

    fun findBestForFacing(facing: CameraLensFacing): CameraCapabilities? {
        return cameras.firstOrNull { it.facing == facing } ?: cameras.firstOrNull()
    }

    fun nextCameraAfter(currentId: String?): CameraCapabilities? {
        if (cameras.isEmpty()) return null
        val currentIdx = cameras.indexOfFirst { it.cameraId == currentId }
        if (currentIdx < 0) return cameras.first()
        return cameras[(currentIdx + 1) % cameras.size]
    }
}

sealed class CameraMediaSaveOutcome {
    data class PhotoSaved(
        val contentUri: Uri,
        val displayName: String,
        val byteCount: Long
    ) : CameraMediaSaveOutcome()

    data class VideoSaved(
        val contentUri: Uri,
        val displayName: String,
        val byteCount: Long
    ) : CameraMediaSaveOutcome()

    data class Failed(
        val message: String,
        val errorCode: GalleryExportError = GalleryExportError.INTERNAL_ERROR
    ) : CameraMediaSaveOutcome()
}

object CameraStudioSupport {

    fun hasCameraPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasRecordAudioPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun requiredPermissionsForMode(
        mode: CameraCaptureMode,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): List<String> {
        val perms = mutableListOf(Manifest.permission.CAMERA)
        if (mode == CameraCaptureMode.VIDEO) {
            perms.add(Manifest.permission.RECORD_AUDIO)
        }
        requiredGalleryWritePermission(sdkInt)?.let { perms.add(it) }
        return perms.distinct()
    }

    fun inspectCameraInventory(context: Context): CameraHardwareInventory {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return CameraHardwareInventory(emptyList())
        return try {
            val ids = manager.cameraIdList ?: emptyArray()
            val caps = ids.mapNotNull { id ->
                try {
                    val chars = manager.getCameraCharacteristics(id)
                    extractCapabilities(id, chars)
                } catch (e: Exception) {
                    Log.w(CAMERA_TAG, "Skipping unreadable camera '$id': ${e.message}")
                    null
                }
            }
            CameraHardwareInventory(caps)
        } catch (e: Exception) {
            Log.e(CAMERA_TAG, "Camera inventory lookup failed: ${e.message}", e)
            CameraHardwareInventory(emptyList())
        }
    }

    internal fun extractCapabilities(
        cameraId: String,
        chars: CameraCharacteristics
    ): CameraCapabilities {
        val facingInt = chars.get(CameraCharacteristics.LENS_FACING) ?: CameraCharacteristics.LENS_FACING_BACK
        val facing = when (facingInt) {
            CameraCharacteristics.LENS_FACING_FRONT -> CameraLensFacing.FRONT
            CameraCharacteristics.LENS_FACING_EXTERNAL -> CameraLensFacing.EXTERNAL
            else -> CameraLensFacing.BACK
        }
        val sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
        val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true

        val zoomRange: Range<Float>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                chars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
        val legacyMaxZoom = chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1.0f
        val minZoom = (zoomRange?.lower ?: 1.0f).coerceAtLeast(0.5f)
        val maxZoom = (zoomRange?.upper ?: legacyMaxZoom).coerceAtLeast(minZoom)

        val aeRange = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
        val aeStep = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)?.toFloat() ?: 0.33f
        val expRange = if (aeRange != null && aeRange.upper >= aeRange.lower) {
            aeRange.lower..aeRange.upper
        } else {
            0..0
        }

        val streamConfig = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val previewSizes = streamConfig?.getOutputSizes(SurfaceTexture::class.java)?.toList().orEmpty()
        val photoSizes = streamConfig?.getOutputSizes(ImageFormat.JPEG)?.toList().orEmpty()

        return CameraCapabilities(
            cameraId = cameraId,
            facing = facing,
            sensorOrientationDegrees = sensorOrientation,
            hasFlash = hasFlash,
            maxZoomRatio = maxZoom,
            minZoomRatio = minZoom,
            exposureRangeSteps = expRange,
            exposureStepEv = aeStep,
            previewSizes = previewSizes,
            photoSizes = photoSizes
        )
    }

    fun chooseOptimalSize(
        choices: List<Size>,
        targetWidth: Int,
        targetHeight: Int,
        maxLongEdge: Int = 1920
    ): Size {
        if (choices.isEmpty()) return Size(1280, 720)
        val clampedChoices = choices.filter { max(it.width, it.height) <= maxLongEdge }
            .ifEmpty { choices }
        val safeW = targetWidth.coerceAtLeast(1)
        val safeH = targetHeight.coerceAtLeast(1)
        val targetRatio = safeW.toFloat() / safeH.toFloat()
        return clampedChoices.minWithOrNull(
            compareBy<Size>(
                { abs((it.width.toFloat() / it.height.coerceAtLeast(1)) - targetRatio) },
                { abs(it.width * it.height - safeW * safeH) }
            )
        ) ?: clampedChoices.first()
    }

    /**
     * Computes a Camera2 crop region [Rect] inside [activeArray] for legacy zoom (API < 30).
     */
    fun computeZoomCropRegion(activeArray: Rect, zoomRatio: Float): Rect {
        val safeZoom = zoomRatio.coerceAtLeast(1.0f)
        if (activeArray.width() <= 0 || activeArray.height() <= 0) return activeArray
        val cropW = (activeArray.width() / safeZoom).roundToInt().coerceIn(2, activeArray.width())
        val cropH = (activeArray.height() / safeZoom).roundToInt().coerceIn(2, activeArray.height())
        val left = activeArray.left + (activeArray.width() - cropW) / 2
        val top = activeArray.top + (activeArray.height() - cropH) / 2
        return Rect(left, top, left + cropW, top + cropH)
    }

    /**
     * Computes a Camera2 AF/AE [MeteringRectangle] from normalized view coordinates [0f..1f].
     */
    fun computeFocusMeteringRect(
        sensorArray: Rect,
        normalizedX: Float,
        normalizedY: Float,
        boxFraction: Float = 0.14f
    ): MeteringRectangle {
        val nx = normalizedX.coerceIn(0f, 1f)
        val ny = normalizedY.coerceIn(0f, 1f)
        val halfW = ((sensorArray.width() * boxFraction) / 2f).roundToInt().coerceAtLeast(16)
        val halfH = ((sensorArray.height() * boxFraction) / 2f).roundToInt().coerceAtLeast(16)
        val cx = (sensorArray.left + nx * sensorArray.width()).roundToInt()
        val cy = (sensorArray.top + ny * sensorArray.height()).roundToInt()
        val left = (cx - halfW).coerceIn(sensorArray.left, (sensorArray.right - halfW * 2).coerceAtLeast(sensorArray.left))
        val top = (cy - halfH).coerceIn(sensorArray.top, (sensorArray.bottom - halfH * 2).coerceAtLeast(sensorArray.top))
        val right = (left + halfW * 2).coerceAtMost(sensorArray.right)
        val bottom = (top + halfH * 2).coerceAtMost(sensorArray.bottom)
        return MeteringRectangle(
            left,
            top,
            (right - left).coerceAtLeast(1),
            (bottom - top).coerceAtLeast(1),
            MeteringRectangle.METERING_WEIGHT_MAX - 1
        )
    }

    fun computeJpegOrientationDegrees(
        sensorOrientation: Int,
        displayRotationDegrees: Int,
        facing: CameraLensFacing
    ): Int {
        return if (facing == CameraLensFacing.FRONT) {
            (sensorOrientation + displayRotationDegrees) % 360
        } else {
            (sensorOrientation - displayRotationDegrees + 360) % 360
        }
    }

    /**
     * Saves captured JPEG bytes to Android MediaStore under Pictures/StoryForge/ with full
     * IS_PENDING protection, null-stream checks, byte count check, and cleanup on failure.
     */
    suspend fun saveCapturedPhotoToMediaStore(
        context: Context,
        jpegBytes: ByteArray,
        titlePrefix: String = "StoryForge_Cam"
    ): CameraMediaSaveOutcome = withContext(Dispatchers.IO) {
        saveCapturedPhotoToMediaStoreInternal(
            context = context,
            jpegBytes = jpegBytes,
            titlePrefix = titlePrefix
        )
    }

    internal fun saveCapturedPhotoToMediaStoreInternal(
        context: Context,
        jpegBytes: ByteArray,
        titlePrefix: String = "StoryForge_Cam",
        sdkInt: Int = Build.VERSION.SDK_INT,
        contentResolverOverride: ContentResolver? = null,
        storagePermissionCheck: (Context, Int) -> Boolean = ::hasLegacyGalleryWritePermission
    ): CameraMediaSaveOutcome {
        if (jpegBytes.isEmpty()) {
            return CameraMediaSaveOutcome.Failed(
                message = "Captured image data was empty (0 bytes).",
                errorCode = GalleryExportError.SOURCE_UNREADABLE
            )
        }
        if (!storagePermissionCheck(context, sdkInt)) {
            return CameraMediaSaveOutcome.Failed(
                message = "Storage permission is required to save photos on Android 9 and below.",
                errorCode = GalleryExportError.STORAGE_PERMISSION_REQUIRED
            )
        }

        val resolver = contentResolverOverride ?: context.contentResolver
        val safeTitle = sanitizeExportFileToken(titlePrefix, fallback = "StoryForge_Cam")
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val displayName = "${safeTitle}_$timeStamp.jpg"

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())
            if (sdkInt >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, PICTURES_RELATIVE_PATH)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val uri = try {
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        } catch (e: Exception) {
            return CameraMediaSaveOutcome.Failed(
                message = "Could not create photo Gallery entry: ${e.localizedMessage ?: e.javaClass.simpleName}",
                errorCode = GalleryExportError.MEDIASTORE_INSERT_FAILED
            )
        } ?: return CameraMediaSaveOutcome.Failed(
            message = "MediaStore rejected photo entry creation.",
            errorCode = GalleryExportError.MEDIASTORE_INSERT_FAILED
        )

        return try {
            val out = resolver.openOutputStream(uri)
                ?: throw GalleryExportException(
                    GalleryExportError.MEDIASTORE_WRITE_FAILED,
                    "Could not open MediaStore photo stream for writing."
                )
            out.use { stream ->
                stream.write(jpegBytes)
                stream.flush()
            }
            if (sdkInt >= Build.VERSION_CODES.Q) {
                val finalizeValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, finalizeValues, null, null)
            }
            CameraMediaSaveOutcome.PhotoSaved(
                contentUri = uri,
                displayName = displayName,
                byteCount = jpegBytes.size.toLong()
            )
        } catch (e: GalleryExportException) {
            runCatching { resolver.delete(uri, null, null) }
            CameraMediaSaveOutcome.Failed(e.message, e.errorCode)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            CameraMediaSaveOutcome.Failed(
                message = "Failed saving captured photo: ${e.localizedMessage ?: e.javaClass.simpleName}",
                errorCode = GalleryExportError.MEDIASTORE_WRITE_FAILED
            )
        }
    }

    /**
     * Validates a recorded MP4 file with [VideoAssetValidator] and commits it to Gallery
     * (`Movies/StoryForge/`) using the hardened [saveVideoToMediaStore] pipeline.
     * Always deletes [recordedTempFile] after attempting save.
     */
    suspend fun saveRecordedVideoToMediaStore(
        context: Context,
        recordedTempFile: File,
        titlePrefix: String = "StoryForge_Cam"
    ): CameraMediaSaveOutcome = withContext(Dispatchers.IO) {
        try {
            val sizeBytes = if (recordedTempFile.exists()) recordedTempFile.length() else 0L
            if (!recordedTempFile.exists() || sizeBytes <= 0L) {
                return@withContext CameraMediaSaveOutcome.Failed(
                    message = "Recorded video file is missing or empty (0 bytes).",
                    errorCode = GalleryExportError.SOURCE_UNREADABLE
                )
            }
            val result = saveVideoToMediaStore(context, recordedTempFile, titlePrefix)
            if (result.isSuccess) {
                val uri = result.getOrThrow()
                CameraMediaSaveOutcome.VideoSaved(
                    contentUri = uri,
                    displayName = recordedTempFile.name,
                    byteCount = sizeBytes
                )
            } else {
                val err = result.exceptionOrNull()
                val code = (err as? GalleryExportException)?.errorCode ?: GalleryExportError.MEDIASTORE_WRITE_FAILED
                CameraMediaSaveOutcome.Failed(
                    message = err?.message ?: "Could not save recorded video to Gallery.",
                    errorCode = code
                )
            }
        } finally {
            safeDeleteTempFile(recordedTempFile)
        }
    }
}

/**
 * Real Android Camera2 session controller supporting live TextureView preview,
 * front/back lens switching, flash/torch, zoom, tap-to-focus, exposure compensation,
 * JPEG still capture, and MediaRecorder MP4 video capture with pause/resume/stop.
 */
class RealCameraController(
    private val context: Context,
    private val onCameraCapabilitiesChanged: (CameraCapabilities?) -> Unit = {},
    private val onError: (String) -> Unit = {},
    private val onPreviewReadyChanged: (Boolean) -> Unit = {}
) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null

    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var previewRequestBuilder: CaptureRequest.Builder? = null
    private var imageReader: ImageReader? = null
    private var mediaRecorder: MediaRecorder? = null
    private var recordingSurface: Surface? = null
    private var activeRecordingFile: File? = null

    private var activeTextureView: TextureView? = null
    private var activeCapabilities: CameraCapabilities? = null
    private var activeCharacteristics: CameraCharacteristics? = null
    private var previewSize: Size = Size(1280, 720)

    private var currentZoomRatio: Float = 1.0f
    private var currentExposureStep: Int = 0
    private var currentFlashMode: CameraFlashMode = CameraFlashMode.OFF
    private val isClosing = AtomicBoolean(false)

    @Volatile
    private var pendingPhotoCallback: ((Result<ByteArray>) -> Unit)? = null

    private fun ensureBackgroundThread(): Handler? {
        if (backgroundThread == null) {
            val thread = HandlerThread("StoryForgeCamera2").apply { start() }
            backgroundThread = thread
            backgroundHandler = Handler(thread.looper)
        }
        return backgroundHandler
    }

    fun getInventory(): CameraHardwareInventory = CameraStudioSupport.inspectCameraInventory(context)

    @SuppressLint("MissingPermission")
    fun openCamera(
        cameraId: String,
        textureView: TextureView,
        displayRotation: Int
    ) {
        if (!CameraStudioSupport.hasCameraPermission(context)) {
            onError("Camera permission has not been granted.")
            return
        }
        val manager = cameraManager ?: run {
            onError("Camera service is unavailable on this device.")
            return
        }
        if (!textureView.isAvailable) {
            return
        }

        closeCameraResources(keepThread = true)
        isClosing.set(false)
        activeTextureView = textureView
        val handler = ensureBackgroundThread()

        try {
            val chars = manager.getCameraCharacteristics(cameraId)
            val caps = CameraStudioSupport.extractCapabilities(cameraId, chars)
            activeCharacteristics = chars
            activeCapabilities = caps
            currentZoomRatio = 1.0f.coerceIn(caps.minZoomRatio, caps.maxZoomRatio)
            currentExposureStep = 0.coerceIn(caps.exposureRangeSteps.first, caps.exposureRangeSteps.last)
            if (!caps.hasFlash) {
                currentFlashMode = CameraFlashMode.OFF
            }
            onCameraCapabilitiesChanged(caps)

            previewSize = CameraStudioSupport.chooseOptimalSize(
                choices = caps.previewSizes,
                targetWidth = textureView.width.coerceAtLeast(720),
                targetHeight = textureView.height.coerceAtLeast(1280),
                maxLongEdge = 1920
            )
            configureTextureTransform(textureView, previewSize, displayRotation)

            val photoSize = CameraStudioSupport.chooseOptimalSize(
                choices = caps.photoSizes,
                targetWidth = 1920,
                targetHeight = 1440,
                maxLongEdge = 4032
            )
            imageReader?.close()
            imageReader = ImageReader.newInstance(photoSize.width, photoSize.height, ImageFormat.JPEG, 2).apply {
                setOnImageAvailableListener({ reader ->
                    val image = try {
                        reader.acquireLatestImage()
                    } catch (_: Exception) {
                        null
                    }
                    if (image != null) {
                        val bytes = image.use { img ->
                            val buffer = img.planes[0].buffer
                            ByteArray(buffer.remaining()).also { buffer.get(it) }
                        }
                        val cb = pendingPhotoCallback
                        pendingPhotoCallback = null
                        cb?.invoke(Result.success(bytes))
                    }
                }, handler)
            }

            manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    if (isClosing.get()) {
                        camera.close()
                        return
                    }
                    cameraDevice = camera
                    startPreviewSession(textureView)
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    if (cameraDevice === camera) {
                        cameraDevice = null
                    }
                    onPreviewReadyChanged(false)
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    if (cameraDevice === camera) {
                        cameraDevice = null
                    }
                    onPreviewReadyChanged(false)
                    onError("Camera hardware error (code $error). Try switching lenses or reopening Camera.")
                }
            }, handler)
        } catch (se: SecurityException) {
            onError("Camera permission denied by system.")
        } catch (cae: CameraAccessException) {
            onError("Unable to access camera hardware: ${cae.localizedMessage ?: cae.reason}")
        } catch (e: Exception) {
            onError("Failed to initialize camera: ${e.localizedMessage ?: e.javaClass.simpleName}")
        }
    }

    private fun startPreviewSession(textureView: TextureView) {
        val device = cameraDevice ?: return
        val handler = backgroundHandler ?: return
        val surfaceTexture = textureView.surfaceTexture ?: return
        surfaceTexture.setDefaultBufferSize(previewSize.width, previewSize.height)
        val previewSurface = Surface(surfaceTexture)
        val readerSurface = imageReader?.surface

        val surfaces = buildList {
            add(previewSurface)
            if (readerSurface != null) add(readerSurface)
        }

        try {
            val builder = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                addTarget(previewSurface)
                set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                applyPreviewControls(this)
            }
            previewRequestBuilder = builder

            @Suppress("DEPRECATION")
            device.createCaptureSession(
                surfaces,
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cameraDevice == null || isClosing.get()) return
                        captureSession = session
                        refreshRepeatingPreview()
                        onPreviewReadyChanged(true)
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        onPreviewReadyChanged(false)
                        onError("Could not configure camera preview session.")
                    }
                },
                handler
            )
        } catch (e: Exception) {
            onPreviewReadyChanged(false)
            onError("Preview start error: ${e.localizedMessage ?: e.javaClass.simpleName}")
        }
    }

    private fun refreshRepeatingPreview() {
        val session = captureSession ?: return
        val builder = previewRequestBuilder ?: return
        val handler = backgroundHandler ?: return
        applyPreviewControls(builder)
        try {
            session.setRepeatingRequest(builder.build(), null, handler)
        } catch (e: Exception) {
            Log.w(CAMERA_TAG, "setRepeatingRequest failed: ${e.message}")
        }
    }

    private fun applyPreviewControls(builder: CaptureRequest.Builder) {
        val caps = activeCapabilities ?: return
        val chars = activeCharacteristics

        builder.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION, currentExposureStep)

        if (caps.hasFlash) {
            when (currentFlashMode) {
                CameraFlashMode.OFF -> {
                    builder.set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_ON)
                    builder.set(CaptureRequest.FLASH_MODE, CameraMetadata.FLASH_MODE_OFF)
                }
                CameraFlashMode.TORCH -> {
                    builder.set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_ON)
                    builder.set(CaptureRequest.FLASH_MODE, CameraMetadata.FLASH_MODE_TORCH)
                }
                CameraFlashMode.ON -> {
                    builder.set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_ON_ALWAYS_FLASH)
                    builder.set(CaptureRequest.FLASH_MODE, CameraMetadata.FLASH_MODE_OFF)
                }
                CameraFlashMode.AUTO -> {
                    builder.set(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_ON_AUTO_FLASH)
                    builder.set(CaptureRequest.FLASH_MODE, CameraMetadata.FLASH_MODE_OFF)
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.set(
                CaptureRequest.CONTROL_ZOOM_RATIO,
                currentZoomRatio.coerceIn(caps.minZoomRatio, caps.maxZoomRatio)
            )
        } else {
            val activeArray = chars?.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
            if (activeArray != null && currentZoomRatio > 1.0f) {
                builder.set(
                    CaptureRequest.SCALER_CROP_REGION,
                    CameraStudioSupport.computeZoomCropRegion(activeArray, currentZoomRatio)
                )
            }
        }
    }

    fun updateZoom(zoomRatio: Float) {
        val caps = activeCapabilities ?: return
        currentZoomRatio = zoomRatio.coerceIn(caps.minZoomRatio, caps.maxZoomRatio)
        refreshRepeatingPreview()
    }

    fun updateExposure(step: Int) {
        val caps = activeCapabilities ?: return
        currentExposureStep = step.coerceIn(caps.exposureRangeSteps.first, caps.exposureRangeSteps.last)
        refreshRepeatingPreview()
    }

    fun updateFlashMode(mode: CameraFlashMode) {
        val caps = activeCapabilities
        currentFlashMode = if (caps?.hasFlash == true) mode else CameraFlashMode.OFF
        refreshRepeatingPreview()
    }

    fun triggerTapToFocus(normalizedX: Float, normalizedY: Float) {
        val session = captureSession ?: return
        val builder = previewRequestBuilder ?: return
        val handler = backgroundHandler ?: return
        val activeArray = activeCharacteristics?.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE) ?: return
        val maxAfRegions = activeCharacteristics?.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AF) ?: 0
        val maxAeRegions = activeCharacteristics?.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AE) ?: 0

        try {
            val rect = CameraStudioSupport.computeFocusMeteringRect(activeArray, normalizedX, normalizedY)
            if (maxAfRegions > 0) {
                builder.set(CaptureRequest.CONTROL_AF_REGIONS, arrayOf(rect))
            }
            if (maxAeRegions > 0) {
                builder.set(CaptureRequest.CONTROL_AE_REGIONS, arrayOf(rect))
            }
            builder.set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_AUTO)
            builder.set(CaptureRequest.CONTROL_AF_TRIGGER, CameraMetadata.CONTROL_AF_TRIGGER_START)
            session.capture(
                builder.build(),
                object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(
                        s: CameraCaptureSession,
                        request: CaptureRequest,
                        result: TotalCaptureResult
                    ) {
                        builder.set(CaptureRequest.CONTROL_AF_TRIGGER, CameraMetadata.CONTROL_AF_TRIGGER_IDLE)
                        builder.set(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                        refreshRepeatingPreview()
                    }
                },
                handler
            )
        } catch (e: Exception) {
            Log.w(CAMERA_TAG, "Tap-to-focus failed: ${e.message}")
        }
    }

    fun captureStillPhoto(
        displayRotationDegrees: Int,
        onCaptured: (Result<ByteArray>) -> Unit
    ) {
        val device = cameraDevice ?: run {
            onCaptured(Result.failure(IllegalStateException("Camera is not ready.")))
            return
        }
        val session = captureSession ?: run {
            onCaptured(Result.failure(IllegalStateException("Preview session is not active.")))
            return
        }
        val targetSurface = imageReader?.surface ?: run {
            onCaptured(Result.failure(IllegalStateException("Image capture surface unavailable.")))
            return
        }
        val handler = backgroundHandler ?: run {
            onCaptured(Result.failure(IllegalStateException("Camera worker thread unavailable.")))
            return
        }
        if (pendingPhotoCallback != null) {
            onCaptured(Result.failure(IllegalStateException("Capture already in progress.")))
            return
        }

        pendingPhotoCallback = onCaptured
        try {
            val caps = activeCapabilities
            val captureBuilder = device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                addTarget(targetSurface)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                applyPreviewControls(this)
                if (caps?.hasFlash == true && currentFlashMode == CameraFlashMode.ON) {
                    set(CaptureRequest.FLASH_MODE, CameraMetadata.FLASH_MODE_SINGLE)
                }
                val orientation = CameraStudioSupport.computeJpegOrientationDegrees(
                    sensorOrientation = caps?.sensorOrientationDegrees ?: 90,
                    displayRotationDegrees = displayRotationDegrees,
                    facing = caps?.facing ?: CameraLensFacing.BACK
                )
                set(CaptureRequest.JPEG_ORIENTATION, orientation)
            }

            session.capture(
                captureBuilder.build(),
                object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureFailed(
                        s: CameraCaptureSession,
                        request: CaptureRequest,
                        failure: android.hardware.camera2.CaptureFailure
                    ) {
                        val cb = pendingPhotoCallback
                        pendingPhotoCallback = null
                        cb?.invoke(Result.failure(IllegalStateException("Photo capture failed (reason ${failure.reason}).")))
                    }
                },
                handler
            )
        } catch (e: Exception) {
            pendingPhotoCallback = null
            onCaptured(Result.failure(e))
        }
    }

    @Suppress("DEPRECATION")
    fun startVideoRecording(
        textureView: TextureView,
        displayRotationDegrees: Int,
        includeAudio: Boolean,
        onStarted: (Result<File>) -> Unit
    ) {
        val device = cameraDevice ?: run {
            onStarted(Result.failure(IllegalStateException("Camera is not ready.")))
            return
        }
        val handler = backgroundHandler ?: run {
            onStarted(Result.failure(IllegalStateException("Camera worker thread unavailable.")))
            return
        }
        val surfaceTexture = textureView.surfaceTexture ?: run {
            onStarted(Result.failure(IllegalStateException("Preview surface unavailable.")))
            return
        }

        val outputDir = File(context.cacheDir, "camera_recordings").apply { mkdirs() }
        val outputFile = File(outputDir, "CAM_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.mp4")
        safeDeleteTempFile(outputFile)

        try {
            captureSession?.close()
            captureSession = null
            releaseRecorder()

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                MediaRecorder()
            }

            val caps = activeCapabilities
            val videoWidth = previewSize.width.coerceAtMost(1920)
            val videoHeight = previewSize.height.coerceAtMost(1080)
            val hasAudioPerm = includeAudio && CameraStudioSupport.hasRecordAudioPermission(context)

            if (hasAudioPerm) {
                recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            }
            recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setOutputFile(outputFile.absolutePath)
            recorder.setVideoEncodingBitRate(10_000_000)
            recorder.setVideoFrameRate(30)
            recorder.setVideoSize(videoWidth, videoHeight)
            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            if (hasAudioPerm) {
                recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                recorder.setAudioEncodingBitRate(128_000)
                recorder.setAudioSamplingRate(44_100)
            }
            val hintDeg = CameraStudioSupport.computeJpegOrientationDegrees(
                sensorOrientation = caps?.sensorOrientationDegrees ?: 90,
                displayRotationDegrees = displayRotationDegrees,
                facing = caps?.facing ?: CameraLensFacing.BACK
            )
            recorder.setOrientationHint(hintDeg)
            recorder.prepare()

            val recSurface = recorder.surface
            mediaRecorder = recorder
            recordingSurface = recSurface
            activeRecordingFile = outputFile

            surfaceTexture.setDefaultBufferSize(previewSize.width, previewSize.height)
            val prevSurface = Surface(surfaceTexture)

            val recordBuilder = device.createCaptureRequest(CameraDevice.TEMPLATE_RECORD).apply {
                addTarget(prevSurface)
                addTarget(recSurface)
                set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO)
                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
                applyPreviewControls(this)
            }
            previewRequestBuilder = recordBuilder

            device.createCaptureSession(
                listOf(prevSurface, recSurface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cameraDevice == null || isClosing.get()) return
                        captureSession = session
                        refreshRepeatingPreview()
                        try {
                            recorder.start()
                            onStarted(Result.success(outputFile))
                        } catch (e: Exception) {
                            releaseRecorder()
                            safeDeleteTempFile(outputFile)
                            onStarted(Result.failure(e))
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        releaseRecorder()
                        safeDeleteTempFile(outputFile)
                        onStarted(Result.failure(IllegalStateException("Failed to configure video recording session.")))
                    }
                },
                handler
            )
        } catch (e: Exception) {
            releaseRecorder()
            safeDeleteTempFile(outputFile)
            onStarted(Result.failure(e))
        }
    }

    fun pauseVideoRecording(): Boolean {
        return try {
            mediaRecorder?.pause()
            true
        } catch (e: Exception) {
            Log.w(CAMERA_TAG, "Pause recording failed: ${e.message}")
            false
        }
    }

    fun resumeVideoRecording(): Boolean {
        return try {
            mediaRecorder?.resume()
            true
        } catch (e: Exception) {
            Log.w(CAMERA_TAG, "Resume recording failed: ${e.message}")
            false
        }
    }

    fun stopVideoRecording(
        textureView: TextureView?,
        reopenPreview: Boolean = true
    ): Result<File> {
        val file = activeRecordingFile
        val recorder = mediaRecorder
        return try {
            recorder?.apply {
                try {
                    stop()
                } catch (e: RuntimeException) {
                    activeRecordingFile = null
                    safeDeleteTempFile(file ?: File(""))
                    throw IllegalStateException("Recording was too short or encoder did not flush.", e)
                }
            }
            releaseRecorder()
            activeRecordingFile = null
            if (reopenPreview && textureView != null && textureView.isAvailable) {
                startPreviewSession(textureView)
            }
            if (file != null && file.exists() && file.length() > 0L) {
                Result.success(file)
            } else {
                Result.failure(IllegalStateException("Recorded video file was missing or empty."))
            }
        } catch (e: Exception) {
            releaseRecorder()
            file?.let { safeDeleteTempFile(it) }
            activeRecordingFile = null
            if (reopenPreview && textureView != null && textureView.isAvailable) {
                startPreviewSession(textureView)
            }
            Result.failure(e)
        }
    }

    private fun releaseRecorder() {
        try {
            mediaRecorder?.reset()
        } catch (_: Exception) {}
        try {
            mediaRecorder?.release()
        } catch (_: Exception) {}
        mediaRecorder = null
        try {
            recordingSurface?.release()
        } catch (_: Exception) {}
        recordingSurface = null
    }

    fun configureTextureTransform(
        textureView: TextureView,
        bufferSize: Size,
        displayRotation: Int
    ) {
        val viewW = textureView.width.toFloat()
        val viewH = textureView.height.toFloat()
        if (viewW <= 0f || viewH <= 0f) return

        val matrix = Matrix()
        val viewRect = android.graphics.RectF(0f, 0f, viewW, viewH)
        val bufferRect = android.graphics.RectF(0f, 0f, bufferSize.height.toFloat(), bufferSize.width.toFloat())
        val centerX = viewRect.centerX()
        val centerY = viewRect.centerY()

        if (displayRotation == Surface.ROTATION_90 || displayRotation == Surface.ROTATION_270) {
            bufferRect.offset(centerX - bufferRect.centerX(), centerY - bufferRect.centerY())
            matrix.setRectToRect(viewRect, bufferRect, Matrix.ScaleToFit.FILL)
            val scale = max(viewH / bufferSize.height.toFloat(), viewW / bufferSize.width.toFloat())
            matrix.postScale(scale, scale, centerX, centerY)
            matrix.postRotate((90 * (displayRotation - 2)).toFloat(), centerX, centerY)
        } else if (displayRotation == Surface.ROTATION_180) {
            matrix.postRotate(180f, centerX, centerY)
        }
        textureView.setTransform(matrix)
    }

    fun close() {
        closeCameraResources(keepThread = false)
    }

    private fun closeCameraResources(keepThread: Boolean) {
        isClosing.set(true)
        pendingPhotoCallback = null
        releaseRecorder()
        activeRecordingFile?.let { safeDeleteTempFile(it) }
        activeRecordingFile = null
        try {
            captureSession?.close()
        } catch (_: Exception) {}
        captureSession = null
        try {
            cameraDevice?.close()
        } catch (_: Exception) {}
        cameraDevice = null
        try {
            imageReader?.close()
        } catch (_: Exception) {}
        imageReader = null
        onPreviewReadyChanged(false)
        if (!keepThread) {
            try {
                backgroundThread?.quitSafely()
            } catch (_: Exception) {}
            backgroundThread = null
            backgroundHandler = null
        }
    }
}
