package com.example.engine

import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.HslAdjustment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Output dimensions for overlay bitmaps matched to the rendered video aspect ratio.
 */
data class ExportOverlayDimensions(
    val width: Int,
    val height: Int
)

/**
 * Computes overlay bitmap dimensions matching the target export aspect ratio and resolution,
 * capped on the long edge to avoid excessive ARGB_8888 heap allocations (e.g., 4K 33 MB per layer).
 */
fun computeExportOverlayDimensions(
    resolution: String,
    cropRatio: String,
    sourceWidth: Int = 0,
    sourceHeight: Int = 0,
    maxLongEdge: Int = 1920
): ExportOverlayDimensions {
    val targetHeight = when {
        resolution.contains("4K", ignoreCase = true) -> 2160
        resolution.contains("2K", ignoreCase = true) -> 1440
        resolution.contains("1080p", ignoreCase = true) -> 1080
        resolution.contains("720p", ignoreCase = true) -> 720
        else -> 1080
    }

    val aspectRatio = when (cropRatio) {
        "16:9" -> 16f / 9f
        "1:1" -> 1f
        "9:16" -> 9f / 16f
        else -> {
            if (sourceWidth > 0 && sourceHeight > 0) {
                sourceWidth.toFloat() / sourceHeight.toFloat()
            } else {
                9f / 16f
            }
        }
    }

    var widthF = targetHeight * aspectRatio
    var heightF = targetHeight.toFloat()

    val safeMaxEdge = maxLongEdge.coerceAtLeast(64).toFloat()
    val longEdge = max(widthF, heightF)
    if (longEdge > safeMaxEdge) {
        val scale = safeMaxEdge / longEdge
        widthF *= scale
        heightF *= scale
    }

    val evenWidth = toEvenDimension(widthF)
    val evenHeight = toEvenDimension(heightF)
    return ExportOverlayDimensions(width = evenWidth, height = evenHeight)
}

private fun toEvenDimension(value: Float): Int {
    val rounded = value.roundToInt().coerceAtLeast(2)
    return if (rounded % 2 == 0) rounded else rounded + 1
}

/**
 * Thread-safe single-slot overlay bitmap cache keyed by visual content state.
 * Never recycles the previous bitmap eagerly because Media3's GL thread may still upload it;
 * references are dropped safely when the key changes or [clear] is called.
 */
class CachedOverlayBitmapProvider<K>(
    private val bitmapFactory: (K) -> Bitmap
) {
    private var lastKey: K? = null
    private var lastBitmap: Bitmap? = null

    @Volatile
    var allocationCount: Int = 0
        private set

    @Synchronized
    fun getOrCreate(key: K): Bitmap {
        val existing = lastBitmap
        if (key == lastKey && existing != null && !existing.isRecycled) {
            return existing
        }
        val created = bitmapFactory(key)
        allocationCount++
        lastKey = key
        lastBitmap = created
        return created
    }

    @Synchronized
    fun clear() {
        lastKey = null
        lastBitmap = null
    }
}

/**
 * Tiny shared 1x1 transparent bitmap (4 bytes) returned when an overlay layer is inactive,
 * avoiding full-frame ARGB_8888 allocations for empty frames.
 */
object EmptyOverlayBitmapHolder {
    @Volatile
    private var cached: Bitmap? = null

    @Synchronized
    fun get(): Bitmap {
        val current = cached
        if (current != null && !current.isRecycled) {
            return current
        }
        val created = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        cached = created
        return created
    }
}

/**
 * Creates a Media3 1.5.1 [HslAdjustment] for non-zero saturation adjustments.
 * Slider range (-50..50) maps directly within Media3's (-100..100) saturation domain.
 */
@OptIn(UnstableApi::class)
fun createSaturationAdjustment(adjSaturation: Float): HslAdjustment? {
    if (adjSaturation == 0f) return null
    return HslAdjustment.Builder()
        .adjustSaturation(adjSaturation.coerceIn(-100f, 100f))
        .build()
}

/**
 * Media3 PCM-16 [AudioProcessor] that applies real volume scaling (0.0x..2.0x)
 * and optional linear fade-in / fade-out envelopes during export.
 */
@OptIn(UnstableApi::class)
class VolumeFadeAudioProcessor(
    rawVolumeGain: Float,
    fadeInDurationMs: Long = 0L,
    fadeOutDurationMs: Long = 0L,
    totalDurationMs: Long = 0L
) : BaseAudioProcessor() {

    val volumeGain: Float = rawVolumeGain.coerceIn(0f, 2f)
    val fadeInMs: Long = fadeInDurationMs.coerceAtLeast(0L)
    val fadeOutMs: Long = fadeOutDurationMs.coerceAtLeast(0L)
    val totalMs: Long = totalDurationMs.coerceAtLeast(0L)

    private var framesProcessed: Long = 0L

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioFormat.NOT_SET
        }
        return if (isConfiguredActive()) inputAudioFormat else AudioFormat.NOT_SET
    }

    override fun isActive(): Boolean {
        return super.isActive() && isConfiguredActive()
    }

    private fun isConfiguredActive(): Boolean {
        return abs(volumeGain - 1f) > 0.001f || fadeInMs > 0L || (fadeOutMs > 0L && totalMs > 0L)
    }

    fun computeSampleGain(timeMs: Long): Float {
        var envelope = 1f
        if (fadeInMs > 0L && timeMs < fadeInMs) {
            envelope = (timeMs.toFloat() / fadeInMs.toFloat()).coerceIn(0f, 1f)
        }
        if (fadeOutMs > 0L && totalMs > 0L) {
            val fadeOutStart = (totalMs - fadeOutMs).coerceAtLeast(0L)
            if (timeMs >= fadeOutStart) {
                val remaining = (totalMs - timeMs).coerceAtLeast(0L)
                val outEnv = (remaining.toFloat() / fadeOutMs.toFloat()).coerceIn(0f, 1f)
                envelope = minOf(envelope, outEnv)
            }
        }
        return (volumeGain * envelope).coerceIn(0f, 2f)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val channelCount = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(1)
        val bytesPerFrame = channelCount * 2
        val outBuffer = replaceOutputBuffer(remaining)

        while (inputBuffer.remaining() >= bytesPerFrame) {
            val timeMs = (framesProcessed * 1000L) / sampleRate
            val gain = computeSampleGain(timeMs)
            for (ch in 0 until channelCount) {
                val sample = inputBuffer.short
                val scaled = (sample * gain).roundToInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
                outBuffer.putShort(scaled)
            }
            framesProcessed++
        }

        // Preserve any trailing bytes safely if buffer wasn't frame-aligned
        while (inputBuffer.hasRemaining()) {
            outBuffer.put(inputBuffer.get())
        }

        outBuffer.flip()
    }

    override fun onFlush() {
        framesProcessed = 0L
    }

    override fun onReset() {
        framesProcessed = 0L
    }
}

/**
 * Builds Media3 audio processors for an exported track (speed + real volume + optional fades).
 */
@OptIn(UnstableApi::class)
fun buildExportAudioProcessors(
    speed: Float = 1.0f,
    volumePercent: Float = 100f,
    fadeInSec: Float = 0f,
    fadeOutSec: Float = 0f,
    totalDurationMs: Long = 0L
): List<AudioProcessor> {
    val processors = mutableListOf<AudioProcessor>()
    if (speed != 1.0f) {
        processors.add(
            SonicAudioProcessor().apply {
                setSpeed(speed)
                setPitch(1.0f)
            }
        )
    }
    val gain = (volumePercent / 100f).coerceIn(0f, 2f)
    val fadeInMs = (fadeInSec * 1000f).roundToInt().toLong().coerceAtLeast(0L)
    val fadeOutMs = (fadeOutSec * 1000f).roundToInt().toLong().coerceAtLeast(0L)
    val needsVolumeOrFade = abs(gain - 1f) > 0.001f || fadeInMs > 0L || (fadeOutMs > 0L && totalDurationMs > 0L)
    if (needsVolumeOrFade) {
        processors.add(
            VolumeFadeAudioProcessor(
                rawVolumeGain = gain,
                fadeInDurationMs = fadeInMs,
                fadeOutDurationMs = fadeOutMs,
                totalDurationMs = totalDurationMs
            )
        )
    }
    return processors
}

/**
 * Handle allowing cancellation of an in-flight render engine (e.g., Media3 Transformer).
 */
interface ExportRenderSession {
    fun cancel()
}

interface ExportRenderCallback {
    fun onCompleted()
    fun onError(message: String, cause: Throwable? = null)
}

sealed class VideoEditorExportOutcome {
    data class Success(
        val contentUri: Uri,
        val fileSizeBytes: Long,
        val displayName: String
    ) : VideoEditorExportOutcome()

    data class Cancelled(
        val message: String = "Export cancelled. Incomplete temporary output was removed."
    ) : VideoEditorExportOutcome()

    data class Failed(
        val message: String,
        val errorCode: GalleryExportError? = null
    ) : VideoEditorExportOutcome()
}

/**
 * Orchestrates honest VideoEditor export execution:
 * - No hardcoded 10-second timeout
 * - No raw-source fallback on failure or cancellation
 * - Validates the real rendered MP4 with VideoAssetValidator BEFORE Gallery commit
 * - Saves to Gallery exclusively through the injected Step 1 hardened saveVideoToMediaStore writer
 * - Always deletes temporary output file on success, failure, and cancellation
 */
object VideoEditorExportCoordinator {

    private sealed class RenderSignal {
        data object Completed : RenderSignal()
        data class Failed(val message: String, val cause: Throwable? = null) : RenderSignal()
    }

    suspend fun runValidatedExport(
        tempOutputFile: File,
        displayName: String,
        startRender: suspend (outputFile: File, callback: ExportRenderCallback) -> ExportRenderSession,
        cancelSessionOnAbort: Boolean = true,
        isUserCancelled: () -> Boolean = { false },
        assetValidator: (File) -> VideoAssetValidator.ValidationResult = { file ->
            VideoAssetValidator.validateVideoFile(file, autoDeleteIfCorrupt = false)
        },
        saveToGallery: suspend (File) -> Result<Uri>,
        onStageChanged: (progressPercent: Int, message: String) -> Unit = { _, _ -> }
    ): VideoEditorExportOutcome {
        val signal = CompletableDeferred<RenderSignal>()
        var session: ExportRenderSession? = null

        return try {
            onStageChanged(5, "Starting Media3 video renderer...")
            safeDeleteTempFile(tempOutputFile)

            session = startRender(
                tempOutputFile,
                object : ExportRenderCallback {
                    override fun onCompleted() {
                        signal.complete(RenderSignal.Completed)
                    }

                    override fun onError(message: String, cause: Throwable?) {
                        signal.complete(RenderSignal.Failed(message, cause))
                    }
                }
            )

            if (isUserCancelled()) {
                session.cancel()
                return VideoEditorExportOutcome.Cancelled()
            }

            when (val outcome = signal.await()) {
                is RenderSignal.Failed -> {
                    if (isUserCancelled()) {
                        VideoEditorExportOutcome.Cancelled()
                    } else {
                        VideoEditorExportOutcome.Failed(
                            message = "Export failed: ${outcome.message}",
                            errorCode = GalleryExportError.INTERNAL_ERROR
                        )
                    }
                }

                is RenderSignal.Completed -> {
                    if (isUserCancelled()) {
                        return VideoEditorExportOutcome.Cancelled()
                    }

                    val outputSize = if (tempOutputFile.exists()) tempOutputFile.length() else 0L
                    if (!tempOutputFile.exists() || outputSize <= 0L) {
                        return VideoEditorExportOutcome.Failed(
                            message = "Export failed: rendered MP4 file is missing or empty.",
                            errorCode = GalleryExportError.SOURCE_UNREADABLE
                        )
                    }

                    onStageChanged(92, "Validating rendered MP4 video stream...")
                    val validation = assetValidator(tempOutputFile)
                    if (!validation.isValid) {
                        return VideoEditorExportOutcome.Failed(
                            message = "Export failed validation: ${validation.errorMessage ?: "invalid video container."}",
                            errorCode = GalleryExportError.INVALID_VIDEO_ASSET
                        )
                    }

                    onStageChanged(96, "Saving verified video to Gallery...")
                    val saveResult = saveToGallery(tempOutputFile)
                    if (saveResult.isSuccess) {
                        val uri = saveResult.getOrThrow()
                        onStageChanged(100, "Video exported and saved to Gallery!")
                        VideoEditorExportOutcome.Success(
                            contentUri = uri,
                            fileSizeBytes = outputSize,
                            displayName = displayName
                        )
                    } else {
                        val err = saveResult.exceptionOrNull()
                        val code = (err as? GalleryExportException)?.errorCode
                            ?: GalleryExportError.MEDIASTORE_WRITE_FAILED
                        VideoEditorExportOutcome.Failed(
                            message = err?.message ?: "Export failed: could not save video to Gallery.",
                            errorCode = code
                        )
                    }
                }
            }
        } catch (ce: CancellationException) {
            if (cancelSessionOnAbort) {
                try {
                    session?.cancel()
                } catch (_: Exception) {}
            }
            throw ce
        } catch (e: Exception) {
            VideoEditorExportOutcome.Failed(
                message = "Export failed: ${e.localizedMessage ?: e.javaClass.simpleName}",
                errorCode = GalleryExportError.INTERNAL_ERROR
            )
        } finally {
            safeDeleteTempFile(tempOutputFile)
        }
    }
}
