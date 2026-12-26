package com.example.engine

import android.content.Context
import android.graphics.ImageFormat
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

private const val REVERSE_TAG = "RealReverseVideoEngine"

/**
 * Explicit audio handling policy for reverse video rendering.
 * StoryForge never silently claims audio was reversed if only video frames were reversed.
 */
enum class ReverseAudioMode {
    REVERSE_PCM,
    MUTED_EXPLICIT
}

sealed class ReverseAudioOutcome {
    data class ReversedPcmToAac(
        val sampleRate: Int,
        val channelCount: Int,
        val durationMs: Long
    ) : ReverseAudioOutcome()

    data object MutedExplicitly : ReverseAudioOutcome()
    data object NoSourceAudio : ReverseAudioOutcome()
    data class UnsupportedDropped(val reason: String) : ReverseAudioOutcome()

    fun userSummary(): String = when (this) {
        is ReversedPcmToAac -> "Audio reversed (PCM→AAC ${sampleRate}Hz ${channelCount}ch)"
        MutedExplicitly -> "Audio muted (as requested)"
        NoSourceAudio -> "No source audio track"
        is UnsupportedDropped -> "Audio omitted: $reason"
    }
}

data class ReverseChunk(
    val index: Int,
    val startMs: Long,
    val endMs: Long
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

data class ReverseVideoDimensions(
    val codedWidth: Int,
    val codedHeight: Int,
    val rotationDegrees: Int
)

data class ReverseVideoRequest(
    val sourceUri: Uri,
    val outputFile: File,
    val startMs: Long = 0L,
    val endMs: Long = -1L,
    val audioMode: ReverseAudioMode = ReverseAudioMode.REVERSE_PCM,
    val maxChunkDurationMs: Long = DEFAULT_CHUNK_DURATION_MS,
    val maxTempBytes: Long = DEFAULT_MAX_TEMP_BYTES,
    val maxFramesInRam: Int = DEFAULT_MAX_FRAMES_IN_RAM,
    val maxLongEdge: Int = 1920,
    val targetBitrateBps: Int = 0
) {
    companion object {
        const val DEFAULT_CHUNK_DURATION_MS = 2_000L
        const val DEFAULT_MAX_TEMP_BYTES = 180L * 1024L * 1024L
        const val DEFAULT_MAX_FRAMES_IN_RAM = 8
    }
}

sealed class ReverseVideoResult {
    data class Success(
        val outputFile: File,
        val frameCount: Int,
        val durationMs: Long,
        val width: Int,
        val height: Int,
        val rotationDegrees: Int,
        val audioOutcome: ReverseAudioOutcome,
        val tempBytesPeak: Long,
        val spilledFramesCount: Int
    ) : ReverseVideoResult()

    data class Cancelled(
        val message: String = "Reverse render cancelled. Temporary files were cleaned up."
    ) : ReverseVideoResult()

    data class Failed(
        val message: String,
        val cause: Throwable? = null
    ) : ReverseVideoResult()
}

/**
 * Pure chunk planner splitting `[startMs, endMs)` into bounded non-overlapping windows
 * ordered from the end of the clip back to the start.
 */
object ReverseChunkPlanner {
    fun planChunks(
        startMs: Long,
        endMs: Long,
        maxChunkDurationMs: Long = ReverseVideoRequest.DEFAULT_CHUNK_DURATION_MS
    ): List<ReverseChunk> {
        val safeStart = startMs.coerceAtLeast(0L)
        if (endMs <= safeStart) return emptyList()
        val chunkLen = maxChunkDurationMs.coerceAtLeast(250L)

        val forwardChunks = mutableListOf<ReverseChunk>()
        var cursor = safeStart
        var idx = 0
        while (cursor < endMs) {
            val nextEnd = minOf(cursor + chunkLen, endMs)
            forwardChunks.add(ReverseChunk(index = idx++, startMs = cursor, endMs = nextEnd))
            cursor = nextEnd
        }
        return forwardChunks.asReversed()
    }
}

/**
 * Computes strictly monotonically increasing output presentation timestamps for reversed frames.
 */
object ReverseTimestampCalculator {
    fun computeReversedPtsUs(
        sourcePtsUs: Long,
        clipStartUs: Long,
        clipEndUs: Long,
        previousOutputPtsUs: Long,
        fallbackFrameStepUs: Long = 33_333L
    ): Long {
        val safeStart = clipStartUs.coerceAtLeast(0L)
        val safeEnd = clipEndUs.coerceAtLeast(safeStart)
        val clampedSource = sourcePtsUs.coerceIn(safeStart, safeEnd)
        val mapped = (safeEnd - clampedSource).coerceAtLeast(0L)
        return if (previousOutputPtsUs < 0L) {
            mapped
        } else {
            val minNext = previousOutputPtsUs + 1L
            if (mapped >= minNext) mapped else max(minNext, previousOutputPtsUs + fallbackFrameStepUs.coerceAtLeast(1L))
        }
    }

    /**
     * Maps a full ordered sequence of ascending source frame timestamps into reversed
     * monotonically increasing output timestamps starting at 0us.
     */
    fun reverseTimestampSequence(
        ascendingSourcePtsUs: List<Long>,
        clipStartUs: Long,
        clipEndUs: Long,
        fallbackFrameStepUs: Long = 33_333L
    ): List<Long> {
        if (ascendingSourcePtsUs.isEmpty()) return emptyList()
        val reversed = ascendingSourcePtsUs.asReversed()
        val rawMappedFirst = (clipEndUs.coerceAtLeast(clipStartUs) - reversed.first().coerceIn(clipStartUs, clipEndUs)).coerceAtLeast(0L)
        val out = ArrayList<Long>(reversed.size)
        var prev = -1L
        for (srcPts in reversed) {
            val candidate = (clipEndUs.coerceAtLeast(clipStartUs) - srcPts.coerceIn(clipStartUs, clipEndUs) - rawMappedFirst)
                .coerceAtLeast(0L)
            val safePts = if (prev < 0L) {
                candidate
            } else if (candidate > prev) {
                candidate
            } else {
                prev + fallbackFrameStepUs.coerceAtLeast(1L)
            }
            out.add(safePts)
            prev = safePts
        }
        return out
    }
}

/**
 * Pure interleaved PCM-16 sample-frame reverser (preserves stereo L/R channel pairing).
 */
object ReversePcmBuffer {
    fun reverseInterleavedPcm16Frames(
        pcmBytes: ByteArray,
        channelCount: Int,
        littleEndian: Boolean = true
    ): ByteArray {
        val safeChannels = channelCount.coerceAtLeast(1)
        val bytesPerFrame = safeChannels * 2
        if (pcmBytes.size < bytesPerFrame) return pcmBytes.copyOf()

        val frameCount = pcmBytes.size / bytesPerFrame
        val out = ByteArray(pcmBytes.size)
        for (frameIdx in 0 until frameCount) {
            val srcOffset = frameIdx * bytesPerFrame
            val dstOffset = (frameCount - 1 - frameIdx) * bytesPerFrame
            // Copy each interleaved frame atomically so L/R sample order stays intact
            System.arraycopy(pcmBytes, srcOffset, out, dstOffset, bytesPerFrame)
        }
        // Preserve any trailing unaligned bytes at the end safely
        val trailingStart = frameCount * bytesPerFrame
        if (trailingStart < pcmBytes.size) {
            System.arraycopy(pcmBytes, trailingStart, out, trailingStart, pcmBytes.size - trailingStart)
        }
        return out
    }
}

/**
 * Pure geometry helper keeping aspect ratio, even encoder dimensions, and rotation hint.
 */
object ReverseVideoGeometry {
    fun computeEncoderDimensions(
        sourceWidth: Int,
        sourceHeight: Int,
        rotationDegrees: Int,
        maxLongEdge: Int = 1920
    ): ReverseVideoDimensions {
        val safeW = sourceWidth.coerceAtLeast(2)
        val safeH = sourceHeight.coerceAtLeast(2)
        val longEdge = max(safeW, safeH)
        val scale = if (longEdge > maxLongEdge && maxLongEdge >= 64) {
            maxLongEdge.toFloat() / longEdge.toFloat()
        } else {
            1.0f
        }
        val evenW = toEven(safeW * scale)
        val evenH = toEven(safeH * scale)
        val normalizedRot = ((rotationDegrees % 360) + 360) % 360
        val snappedRot = when {
            normalizedRot in 45..134 -> 90
            normalizedRot in 135..224 -> 180
            normalizedRot in 225..314 -> 270
            else -> 0
        }
        return ReverseVideoDimensions(evenW, evenH, snappedRot)
    }

    fun estimateBitrateBps(width: Int, height: Int, fps: Int): Int {
        val pixels = width.toLong() * height.toLong()
        val safeFps = fps.coerceIn(15, 60)
        // ~0.12 bits per pixel per frame, clamped between 1.5 Mbps and 20 Mbps
        val raw = (pixels * safeFps * 0.12).toLong()
        return raw.coerceIn(1_500_000L, 20_000_000L).toInt()
    }

    private fun toEven(value: Float): Int {
        val rounded = value.roundToInt().coerceAtLeast(2)
        return if (rounded % 2 == 0) rounded else rounded + 1
    }
}

/**
 * Tracks temporary disk bytes strictly and guarantees safe recursive cleanup.
 */
class ReverseTempStorageGuard(
    val rootDir: File,
    val maxTempBytes: Long
) {
    @Volatile
    private var currentBytes: Long = 0L

    @Volatile
    var peakBytes: Long = 0L
        private set

    init {
        rootDir.mkdirs()
    }

    @Synchronized
    fun recordAdded(bytes: Long) {
        if (bytes <= 0L) return
        val next = currentBytes + bytes
        if (next > maxTempBytes) {
            throw IOException(
                "Reverse temporary storage limit exceeded (${next / (1024 * 1024)} MB > ${maxTempBytes / (1024 * 1024)} MB)."
            )
        }
        currentBytes = next
        if (next > peakBytes) peakBytes = next
    }

    @Synchronized
    fun recordRemoved(bytes: Long) {
        if (bytes <= 0L) return
        currentBytes = (currentBytes - bytes).coerceAtLeast(0L)
    }

    fun currentUsedBytes(): Long = currentBytes

    fun deleteFileTracked(file: File?) {
        if (file == null || !file.exists()) return
        val len = file.length()
        if (file.delete()) {
            recordRemoved(len)
        }
    }

    fun cleanupAll() {
        runCatching {
            if (rootDir.exists()) {
                rootDir.deleteRecursively()
            }
        }
        currentBytes = 0L
    }
}

/**
 * Bounded frame store keeping at most [maxFramesInRam] decoded YUV frames in memory
 * and spilling excess frames to temp disk files, then popping strictly in LIFO (reverse) order.
 */
class BoundedReverseFrameStore<T>(
    private val maxFramesInRam: Int,
    private val spillDir: File,
    private val storageGuard: ReverseTempStorageGuard,
    private val serialize: (T) -> ByteArray,
    private val deserialize: (ByteArray) -> T
) {
    private sealed class Entry<T> {
        data class InMemory<T>(val value: T) : Entry<T>()
        data class OnDisk<T>(val file: File, val byteCount: Long) : Entry<T>()
    }

    private val entries = mutableListOf<Entry<T>>()
    private var inMemoryCount = 0

    var spilledCount: Int = 0
        private set

    val size: Int get() = entries.size

    init {
        spillDir.mkdirs()
    }

    fun push(value: T) {
        if (inMemoryCount < maxFramesInRam.coerceAtLeast(1)) {
            entries.add(Entry.InMemory(value))
            inMemoryCount++
        } else {
            val bytes = serialize(value)
            storageGuard.recordAdded(bytes.size.toLong())
            val file = File(spillDir, "f_${entries.size.toString().padStart(6, '0')}.bin")
            try {
                BufferedOutputStream(FileOutputStream(file)).use { bos ->
                    bos.write(bytes)
                }
                entries.add(Entry.OnDisk(file, bytes.size.toLong()))
                spilledCount++
            } catch (e: Exception) {
                if (file.exists()) file.delete()
                storageGuard.recordRemoved(bytes.size.toLong())
                throw e
            }
        }
    }

    /**
     * Pops and deletes the most recently pushed frame (reverse chronological order).
     */
    fun popReverse(): T? {
        if (entries.isEmpty()) return null
        return when (val entry = entries.removeAt(entries.lastIndex)) {
            is Entry.InMemory -> {
                inMemoryCount = (inMemoryCount - 1).coerceAtLeast(0)
                entry.value
            }
            is Entry.OnDisk -> {
                val bytes = try {
                    BufferedInputStream(FileInputStream(entry.file)).use { it.readBytes() }
                } finally {
                    storageGuard.deleteFileTracked(entry.file)
                }
                deserialize(bytes)
            }
        }
    }

    fun clear() {
        for (entry in entries) {
            if (entry is Entry.OnDisk) {
                storageGuard.deleteFileTracked(entry.file)
            }
        }
        entries.clear()
        inMemoryCount = 0
        runCatching {
            if (spillDir.exists()) spillDir.deleteRecursively()
        }
    }
}

/**
 * Simple serializable frame record used by the real YUV420 reverse pipeline.
 */
data class YuvFrameRecord(
    val sourcePtsUs: Long,
    val width: Int,
    val height: Int,
    val yuvBytes: ByteArray
) {
    fun toBinary(): ByteArray {
        val buf = ByteBuffer.allocate(16 + yuvBytes.size).order(ByteOrder.LITTLE_ENDIAN)
        buf.putLong(sourcePtsUs)
        buf.putInt(width)
        buf.putInt(height)
        buf.put(yuvBytes)
        return buf.array()
    }

    companion object {
        fun fromBinary(bytes: ByteArray): YuvFrameRecord {
            val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val pts = buf.long
            val w = buf.int
            val h = buf.int
            val payload = ByteArray(buf.remaining())
            buf.get(payload)
            return YuvFrameRecord(pts, w, h, payload)
        }
    }
}

/**
 * Real, chunked Android reverse video + audio engine built strictly on Android SDK APIs:
 * `MediaExtractor` + `MediaCodec` + `MediaMuxer` (zero new dependencies, zero fake flags).
 *
 * Guarantees:
 * - Decodes frames in bounded 2s chunks from the end of the clip back to the start.
 * - Spills excess frames to disk so RAM stays bounded even for long videos.
 * - Encodes genuinely reversed frames into a playable H.264 MP4 with monotonic PTS and rotation hint.
 * - Optionally reverses PCM-16 audio frames into AAC (never silently claiming audio reversal).
 * - Reports honest progress, supports cooperative cancellation, validates final MP4, and cleans all temp files.
 */
object RealReverseVideoEngine {

    private const val CODEC_TIMEOUT_US = 10_000L

    suspend fun reverseClip(
        context: Context,
        request: ReverseVideoRequest,
        isCancelled: () -> Boolean = { false },
        onProgress: (percent: Int, statusMessage: String) -> Unit = { _, _ -> }
    ): ReverseVideoResult = withContext(Dispatchers.IO) {
        val sessionId = UUID.randomUUID().toString().take(8)
        val tempRoot = File(context.cacheDir, "reverse_tmp_$sessionId")
        val storageGuard = ReverseTempStorageGuard(tempRoot, request.maxTempBytes)
        val tempVideoOnly = File(tempRoot, "rev_video_only.mp4")
        val tempAudioOnly = File(tempRoot, "rev_audio_only.m4a")

        try {
            if (isCancelled()) return@withContext ReverseVideoResult.Cancelled()
            request.outputFile.parentFile?.mkdirs()
            if (request.outputFile.exists()) request.outputFile.delete()

            onProgress(2, "Inspecting source video for reverse rendering...")
            val meta = probeSourceMetadata(context, request.sourceUri)
                ?: return@withContext ReverseVideoResult.Failed("Source video could not be opened or has no readable video track.")

            val clipStartMs = request.startMs.coerceIn(0L, max(0L, meta.durationMs - 100L))
            val clipEndMs = if (request.endMs > clipStartMs) {
                minOf(request.endMs, meta.durationMs)
            } else {
                meta.durationMs
            }
            if (clipEndMs <= clipStartMs) {
                return@withContext ReverseVideoResult.Failed("Selected clip range is empty or invalid for reverse rendering.")
            }

            val chunks = ReverseChunkPlanner.planChunks(
                startMs = clipStartMs,
                endMs = clipEndMs,
                maxChunkDurationMs = request.maxChunkDurationMs
            )
            if (chunks.isEmpty()) {
                return@withContext ReverseVideoResult.Failed("No valid chunks planned for reverse rendering.")
            }

            val dims = ReverseVideoGeometry.computeEncoderDimensions(
                sourceWidth = meta.width,
                sourceHeight = meta.height,
                rotationDegrees = meta.rotationDegrees,
                maxLongEdge = request.maxLongEdge
            )
            val fps = meta.frameRate.coerceIn(15, 60)
            val bitrateBps = if (request.targetBitrateBps > 0) {
                request.targetBitrateBps
            } else {
                ReverseVideoGeometry.estimateBitrateBps(dims.codedWidth, dims.codedHeight, fps)
            }
            val fallbackStepUs = (1_000_000L / fps.toLong()).coerceAtLeast(1_000L)

            // 1. Reverse Video Track (chunk by chunk, back to front)
            val videoEncodeResult = reverseVideoTrackToMp4(
                context = context,
                sourceUri = request.sourceUri,
                outputFile = tempVideoOnly,
                chunks = chunks,
                clipStartUs = clipStartMs * 1000L,
                clipEndUs = clipEndMs * 1000L,
                codedWidth = dims.codedWidth,
                codedHeight = dims.codedHeight,
                rotationDegrees = dims.rotationDegrees,
                fps = fps,
                bitrateBps = bitrateBps,
                fallbackStepUs = fallbackStepUs,
                maxFramesInRam = request.maxFramesInRam,
                storageGuard = storageGuard,
                tempRoot = tempRoot,
                isCancelled = isCancelled,
                onProgress = onProgress
            )
            if (videoEncodeResult.cancelled) {
                return@withContext ReverseVideoResult.Cancelled()
            }
            if (videoEncodeResult.frameCount <= 0 || !tempVideoOnly.exists() || tempVideoOnly.length() <= 0L) {
                return@withContext ReverseVideoResult.Failed(
                    videoEncodeResult.errorMessage ?: "Reverse video encoder produced no frames."
                )
            }

            // 2. Explicit Audio Track Processing (Reversed PCM→AAC or explicit mute/drop)
            val audioOutcome: ReverseAudioOutcome = when {
                request.audioMode == ReverseAudioMode.MUTED_EXPLICIT -> {
                    ReverseAudioOutcome.MutedExplicitly
                }
                !meta.hasAudio -> {
                    ReverseAudioOutcome.NoSourceAudio
                }
                else -> {
                    onProgress(82, "Reversing audio waveform (PCM→AAC)...")
                    reverseAudioTrackToM4a(
                        context = context,
                        sourceUri = request.sourceUri,
                        outputFile = tempAudioOnly,
                        chunks = chunks,
                        clipStartUs = clipStartMs * 1000L,
                        clipEndUs = clipEndMs * 1000L,
                        storageGuard = storageGuard,
                        tempRoot = tempRoot,
                        isCancelled = isCancelled
                    )
                }
            }
            if (isCancelled()) return@withContext ReverseVideoResult.Cancelled()

            // 3. Final Lossless Remux into target output MP4
            onProgress(93, "Finalizing reversed MP4 container...")
            val hasReversedAudioFile = audioOutcome is ReverseAudioOutcome.ReversedPcmToAac &&
                tempAudioOnly.exists() && tempAudioOnly.length() > 0L

            remuxTracksToMp4(
                videoMp4 = tempVideoOnly,
                audioM4a = if (hasReversedAudioFile) tempAudioOnly else null,
                outputMp4 = request.outputFile,
                orientationHintDegrees = dims.rotationDegrees
            )

            if (isCancelled()) {
                runCatching { request.outputFile.delete() }
                return@withContext ReverseVideoResult.Cancelled()
            }

            // 4. Validate Final MP4 before reporting Success
            onProgress(97, "Validating reversed MP4 stream...")
            val validation = VideoAssetValidator.validateVideoFile(request.outputFile, autoDeleteIfCorrupt = false)
            if (!validation.isValid) {
                runCatching { request.outputFile.delete() }
                return@withContext ReverseVideoResult.Failed(
                    "Reversed MP4 failed validation: ${validation.errorMessage ?: "Invalid container"}"
                )
            }

            onProgress(100, "Reverse render complete (${audioOutcome.userSummary()})")
            ReverseVideoResult.Success(
                outputFile = request.outputFile,
                frameCount = videoEncodeResult.frameCount,
                durationMs = validation.durationMs.coerceAtLeast(clipEndMs - clipStartMs),
                width = validation.width.takeIf { it > 0 } ?: dims.codedWidth,
                height = validation.height.takeIf { it > 0 } ?: dims.codedHeight,
                rotationDegrees = dims.rotationDegrees,
                audioOutcome = audioOutcome,
                tempBytesPeak = storageGuard.peakBytes,
                spilledFramesCount = videoEncodeResult.spilledFrames
            )
        } catch (ce: CancellationException) {
            runCatching { request.outputFile.delete() }
            ReverseVideoResult.Cancelled()
        } catch (e: Exception) {
            Log.e(REVERSE_TAG, "Reverse video render failed: ${e.message}", e)
            runCatching { request.outputFile.delete() }
            ReverseVideoResult.Failed(e.localizedMessage ?: "Reverse video rendering failed.", e)
        } finally {
            storageGuard.cleanupAll()
        }
    }

    private data class SourceMetadata(
        val width: Int,
        val height: Int,
        val durationMs: Long,
        val rotationDegrees: Int,
        val frameRate: Int,
        val hasAudio: Boolean
    )

    private fun probeSourceMetadata(context: Context, uri: Uri): SourceMetadata? {
        val extractor = MediaExtractor()
        var rotation = 0
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }

        return try {
            extractor.setDataSource(context, uri, null)
            var videoFmt: MediaFormat? = null
            var hasAudio = false
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") && videoFmt == null) {
                    videoFmt = fmt
                } else if (mime.startsWith("audio/")) {
                    hasAudio = true
                }
            }
            val vf = videoFmt ?: return null
            val width = if (vf.containsKey(MediaFormat.KEY_WIDTH)) vf.getInteger(MediaFormat.KEY_WIDTH) else 0
            val height = if (vf.containsKey(MediaFormat.KEY_HEIGHT)) vf.getInteger(MediaFormat.KEY_HEIGHT) else 0
            val durUs = if (vf.containsKey(MediaFormat.KEY_DURATION)) vf.getLong(MediaFormat.KEY_DURATION) else 0L
            if (vf.containsKey(MediaFormat.KEY_ROTATION)) {
                rotation = vf.getInteger(MediaFormat.KEY_ROTATION)
            }
            val fps = if (vf.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                vf.getInteger(MediaFormat.KEY_FRAME_RATE).coerceIn(15, 60)
            } else 30
            if (width <= 0 || height <= 0 || durUs <= 0L) return null
            SourceMetadata(
                width = width,
                height = height,
                durationMs = durUs / 1000L,
                rotationDegrees = rotation,
                frameRate = fps,
                hasAudio = hasAudio
            )
        } catch (e: Exception) {
            Log.e(REVERSE_TAG, "probeSourceMetadata failed", e)
            null
        } finally {
            runCatching { extractor.release() }
        }
    }

    private data class VideoReversePassResult(
        val frameCount: Int,
        val spilledFrames: Int,
        val cancelled: Boolean = false,
        val errorMessage: String? = null
    )

    private fun reverseVideoTrackToMp4(
        context: Context,
        sourceUri: Uri,
        outputFile: File,
        chunks: List<ReverseChunk>,
        clipStartUs: Long,
        clipEndUs: Long,
        codedWidth: Int,
        codedHeight: Int,
        rotationDegrees: Int,
        fps: Int,
        bitrateBps: Int,
        fallbackStepUs: Long,
        maxFramesInRam: Int,
        storageGuard: ReverseTempStorageGuard,
        tempRoot: File,
        isCancelled: () -> Boolean,
        onProgress: (Int, String) -> Unit
    ): VideoReversePassResult {
        val extractor = MediaExtractor()
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var muxerTrackIdx = -1
        var totalFramesEncoded = 0
        var totalSpilled = 0
        var lastOutputPtsUs = -1L

        try {
            extractor.setDataSource(context, sourceUri, null)
            var videoTrackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/")) {
                    videoTrackIndex = i
                    inputFormat = fmt
                    break
                }
            }
            if (videoTrackIndex < 0 || inputFormat == null) {
                return VideoReversePassResult(0, 0, errorMessage = "No video track found in source.")
            }
            extractor.selectTrack(videoTrackIndex)
            val inputMime = inputFormat.getString(MediaFormat.KEY_MIME)
                ?: return VideoReversePassResult(0, 0, errorMessage = "Missing video MIME type.")

            val encFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, codedWidth, codedHeight).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            val enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder = enc
            enc.configure(encFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            enc.start()

            val mx = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = mx
            mx.setOrientationHint(rotationDegrees)

            val encBufferInfo = MediaCodec.BufferInfo()
            val drainEncoder: (Boolean) -> Unit = { eos ->
                var eosQueued = !eos
                var eosRetries = 0
                while (true) {
                    if (!eosQueued) {
                        val idx = enc.dequeueInputBuffer(CODEC_TIMEOUT_US)
                        if (idx >= 0) {
                            enc.queueInputBuffer(
                                idx,
                                0,
                                0,
                                max(0L, lastOutputPtsUs + fallbackStepUs),
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            eosQueued = true
                        } else {
                            eosRetries++
                            if (eosRetries > 50) {
                                eosQueued = true
                            }
                        }
                    }
                    val outIdx = enc.dequeueOutputBuffer(encBufferInfo, CODEC_TIMEOUT_US)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (eosQueued && !eos) break else if (eos && eosRetries > 50) break
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                muxerTrackIdx = mx.addTrack(enc.outputFormat)
                                mx.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = enc.getOutputBuffer(outIdx)
                            if (outBuf != null && encBufferInfo.size > 0 && muxerStarted) {
                                if ((encBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                    outBuf.position(encBufferInfo.offset)
                                    outBuf.limit(encBufferInfo.offset + encBufferInfo.size)
                                    mx.writeSampleData(muxerTrackIdx, outBuf, encBufferInfo)
                                }
                            }
                            val isEos = (encBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            enc.releaseOutputBuffer(outIdx, false)
                            if (isEos) break
                        }
                    }
                }
            }

            // Process each chunk in reverse chronological order (last -> first)
            chunks.forEachIndexed { chunkPos, chunk ->
                if (isCancelled()) return VideoReversePassResult(totalFramesEncoded, totalSpilled, cancelled = true)
                val basePct = 5 + ((chunkPos.toFloat() / chunks.size.toFloat()) * 72f).roundToInt()
                onProgress(basePct, "Reversing video chunk ${chunkPos + 1}/${chunks.size}...")

                val chunkDir = File(tempRoot, "v_chunk_${chunk.index}")
                val store = BoundedReverseFrameStore(
                    maxFramesInRam = maxFramesInRam,
                    spillDir = chunkDir,
                    storageGuard = storageGuard,
                    serialize = { it.toBinary() },
                    deserialize = { YuvFrameRecord.fromBinary(it) }
                )

                try {
                    val chunkStartUs = chunk.startMs * 1000L
                    val chunkEndUs = chunk.endMs * 1000L
                    decodeChunkFrames(
                        extractor = extractor,
                        inputMime = inputMime,
                        inputFormat = inputFormat,
                        chunkStartUs = chunkStartUs,
                        chunkEndUs = chunkEndUs,
                        targetWidth = codedWidth,
                        targetHeight = codedHeight,
                        store = store,
                        isCancelled = isCancelled
                    )
                    totalSpilled += store.spilledCount

                    // Pop frames in exact reverse chronological order and feed encoder
                    while (store.size > 0) {
                        if (isCancelled()) return VideoReversePassResult(totalFramesEncoded, totalSpilled, cancelled = true)
                        val frame = store.popReverse() ?: break
                        val outPtsUs = ReverseTimestampCalculator.computeReversedPtsUs(
                            sourcePtsUs = frame.sourcePtsUs,
                            clipStartUs = clipStartUs,
                            clipEndUs = clipEndUs,
                            previousOutputPtsUs = lastOutputPtsUs,
                            fallbackFrameStepUs = fallbackStepUs
                        )
                        lastOutputPtsUs = outPtsUs

                        var inIdx = enc.dequeueInputBuffer(CODEC_TIMEOUT_US)
                        var retries = 0
                        while (inIdx < 0 && retries < 25) {
                            if (isCancelled()) return VideoReversePassResult(totalFramesEncoded, totalSpilled, cancelled = true)
                            drainEncoder(false)
                            inIdx = enc.dequeueInputBuffer(CODEC_TIMEOUT_US)
                            retries++
                        }
                        if (inIdx >= 0) {
                            val inImg = enc.getInputImage(inIdx)
                            if (inImg != null) {
                                writeI420ToInputImage(frame.yuvBytes, codedWidth, codedHeight, inImg)
                                enc.queueInputBuffer(inIdx, 0, frame.yuvBytes.size, outPtsUs, 0)
                            } else {
                                val inBuf = enc.getInputBuffer(inIdx)
                                if (inBuf != null) {
                                    inBuf.clear()
                                    val copyLen = minOf(inBuf.remaining(), frame.yuvBytes.size)
                                    inBuf.put(frame.yuvBytes, 0, copyLen)
                                    enc.queueInputBuffer(inIdx, 0, copyLen, outPtsUs, 0)
                                }
                            }
                            totalFramesEncoded++
                        }
                        drainEncoder(false)
                    }
                } finally {
                    store.clear()
                }
            }

            if (totalFramesEncoded > 0) {
                drainEncoder(true)
            }

            return VideoReversePassResult(
                frameCount = totalFramesEncoded,
                spilledFrames = totalSpilled
            )
        } catch (e: Exception) {
            Log.e(REVERSE_TAG, "reverseVideoTrackToMp4 failed", e)
            return VideoReversePassResult(
                frameCount = totalFramesEncoded,
                spilledFrames = totalSpilled,
                errorMessage = e.localizedMessage ?: "Video reverse encoding error."
            )
        } finally {
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun decodeChunkFrames(
        extractor: MediaExtractor,
        inputMime: String,
        inputFormat: MediaFormat,
        chunkStartUs: Long,
        chunkEndUs: Long,
        targetWidth: Int,
        targetHeight: Int,
        store: BoundedReverseFrameStore<YuvFrameRecord>,
        isCancelled: () -> Boolean
    ) {
        val decoder = MediaCodec.createDecoderByType(inputMime)
        try {
            inputFormat.setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
            )
            decoder.configure(inputFormat, null, null, 0)
            decoder.start()

            extractor.seekTo(chunkStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                if (isCancelled()) throw CancellationException("Cancelled during frame decode")

                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            val samplePtsUs = extractor.sampleTime
                            if (sampleSize < 0 || samplePtsUs > chunkEndUs + 200_000L) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(inIdx, 0, sampleSize, samplePtsUs, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(info, CODEC_TIMEOUT_US)
                if (outIdx >= 0) {
                    val isEos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    if (info.size > 0 && info.presentationTimeUs in chunkStartUs..chunkEndUs) {
                        val image = decoder.getOutputImage(outIdx)
                        if (image != null) {
                            val i420 = extractScaledI420(image, targetWidth, targetHeight)
                            store.push(YuvFrameRecord(info.presentationTimeUs, targetWidth, targetHeight, i420))
                            image.close()
                        }
                    }
                    decoder.releaseOutputBuffer(outIdx, false)
                    if (isEos) outputDone = true
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                    outputDone = true
                }
            }
        } finally {
            runCatching { decoder.stop() }
            runCatching { decoder.release() }
        }
    }

    /**
     * Converts any YUV_420_888 [Image] into a tightly packed I420 byte array resized with
     * nearest-neighbor sampling if dimensions differ from encoder target.
     */
    private fun extractScaledI420(image: Image, dstW: Int, dstH: Int): ByteArray {
        val srcW = image.width
        val srcH = image.height
        val out = ByteArray((dstW * dstH * 3) / 2)
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer

        val yRowStride = yPlane.rowStride
        val yPixStride = yPlane.pixelStride
        val uRowStride = uPlane.rowStride
        val uPixStride = uPlane.pixelStride
        val vRowStride = vPlane.rowStride
        val vPixStride = vPlane.pixelStride

        var outPos = 0
        for (dy in 0 until dstH) {
            val sy = if (srcH == dstH) dy else (dy * srcH) / dstH
            val rowBase = sy * yRowStride
            for (dx in 0 until dstW) {
                val sx = if (srcW == dstW) dx else (dx * srcW) / dstW
                val idx = rowBase + sx * yPixStride
                out[outPos++] = if (idx in 0 until yBuf.limit()) yBuf.get(idx) else 16
            }
        }

        val chromaW = dstW / 2
        val chromaH = dstH / 2
        val srcChromaW = (srcW / 2).coerceAtLeast(1)
        val srcChromaH = (srcH / 2).coerceAtLeast(1)

        for (cy in 0 until chromaH) {
            val scy = if (srcChromaH == chromaH) cy else (cy * srcChromaH) / chromaH
            val uRow = scy * uRowStride
            for (cx in 0 until chromaW) {
                val scx = if (srcChromaW == chromaW) cx else (cx * srcChromaW) / chromaW
                val idx = uRow + scx * uPixStride
                out[outPos++] = if (idx in 0 until uBuf.limit()) uBuf.get(idx) else 128.toByte()
            }
        }

        for (cy in 0 until chromaH) {
            val scy = if (srcChromaH == chromaH) cy else (cy * srcChromaH) / chromaH
            val vRow = scy * vRowStride
            for (cx in 0 until chromaW) {
                val scx = if (srcChromaW == chromaW) cx else (cx * srcChromaW) / chromaW
                val idx = vRow + scx * vPixStride
                out[outPos++] = if (idx in 0 until vBuf.limit()) vBuf.get(idx) else 128.toByte()
            }
        }

        return out
    }

    private fun writeI420ToInputImage(i420: ByteArray, width: Int, height: Int, image: Image) {
        val ySize = width * height
        val chromaW = width / 2
        val chromaH = height / 2
        val chromaSize = chromaW * chromaH

        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        writePlane(i420, 0, width, height, yPlane.buffer, yPlane.rowStride, yPlane.pixelStride)
        writePlane(i420, ySize, chromaW, chromaH, uPlane.buffer, uPlane.rowStride, uPlane.pixelStride)
        writePlane(i420, ySize + chromaSize, chromaW, chromaH, vPlane.buffer, vPlane.rowStride, vPlane.pixelStride)
    }

    private fun writePlane(
        src: ByteArray,
        srcOffset: Int,
        w: Int,
        h: Int,
        dst: ByteBuffer,
        rowStride: Int,
        pixelStride: Int
    ) {
        val limit = dst.limit()
        for (row in 0 until h) {
            val dstRow = row * rowStride
            val srcRow = srcOffset + row * w
            for (col in 0 until w) {
                val dstIdx = dstRow + col * pixelStride
                if (dstIdx < limit && srcRow + col < src.size) {
                    dst.put(dstIdx, src[srcRow + col])
                }
            }
        }
    }

    private fun reverseAudioTrackToM4a(
        context: Context,
        sourceUri: Uri,
        outputFile: File,
        chunks: List<ReverseChunk>,
        clipStartUs: Long,
        clipEndUs: Long,
        storageGuard: ReverseTempStorageGuard,
        tempRoot: File,
        isCancelled: () -> Boolean
    ): ReverseAudioOutcome {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        try {
            extractor.setDataSource(context, sourceUri, null)
            var audioTrackIdx = -1
            var audioFmt: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIdx = i
                    audioFmt = fmt
                    break
                }
            }
            if (audioTrackIdx < 0 || audioFmt == null) {
                return ReverseAudioOutcome.NoSourceAudio
            }
            val inputMime = audioFmt.getString(MediaFormat.KEY_MIME)
                ?: return ReverseAudioOutcome.UnsupportedDropped("Missing audio MIME type.")
            val sampleRate = if (audioFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) audioFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
            val channelCount = if (audioFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) audioFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
            extractor.selectTrack(audioTrackIdx)

            val audioChunkDir = File(tempRoot, "rev_audio_chunks").apply { mkdirs() }
            val reversedChunkFiles = mutableListOf<File>()

            // Decode each chunk in reverse order, reverse PCM-16 frames, spill to bounded temp files
            chunks.forEachIndexed { idx, chunk ->
                if (isCancelled()) throw CancellationException("Cancelled during audio reverse")
                val dec = MediaCodec.createDecoderByType(inputMime)
                decoder = dec
                dec.configure(audioFmt, null, null, 0)
                dec.start()

                val chunkStartUs = chunk.startMs * 1000L
                val chunkEndUs = chunk.endMs * 1000L
                extractor.seekTo(chunkStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

                val chunkPcm = java.io.ByteArrayOutputStream()
                val info = MediaCodec.BufferInfo()
                var inDone = false
                var outDone = false
                try {
                    while (!outDone) {
                        if (isCancelled()) throw CancellationException("Cancelled during audio decode")
                        if (!inDone) {
                            val inIdx = dec.dequeueInputBuffer(CODEC_TIMEOUT_US)
                            if (inIdx >= 0) {
                                val inBuf = dec.getInputBuffer(inIdx)
                                if (inBuf != null) {
                                    val sz = extractor.readSampleData(inBuf, 0)
                                    val pts = extractor.sampleTime
                                    if (sz < 0 || pts > chunkEndUs + 200_000L) {
                                        dec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                        inDone = true
                                    } else {
                                        dec.queueInputBuffer(inIdx, 0, sz, pts, 0)
                                        extractor.advance()
                                    }
                                }
                            }
                        }
                        val outIdx = dec.dequeueOutputBuffer(info, CODEC_TIMEOUT_US)
                        if (outIdx >= 0) {
                            val isEos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            if (info.size > 0 && info.presentationTimeUs in chunkStartUs..chunkEndUs) {
                                val outBuf = dec.getOutputBuffer(outIdx)
                                if (outBuf != null) {
                                    outBuf.position(info.offset)
                                    outBuf.limit(info.offset + info.size)
                                    val tmp = ByteArray(info.size)
                                    outBuf.get(tmp)
                                    chunkPcm.write(tmp)
                                }
                            }
                            dec.releaseOutputBuffer(outIdx, false)
                            if (isEos) outDone = true
                        } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inDone) {
                            outDone = true
                        }
                    }
                } finally {
                    runCatching { dec.stop() }
                    runCatching { dec.release() }
                    decoder = null
                }

                val reversedBytes = ReversePcmBuffer.reverseInterleavedPcm16Frames(chunkPcm.toByteArray(), channelCount)
                if (reversedBytes.isNotEmpty()) {
                    storageGuard.recordAdded(reversedBytes.size.toLong())
                    val chunkFile = File(audioChunkDir, "a_${idx.toString().padStart(5, '0')}.pcm")
                    BufferedOutputStream(FileOutputStream(chunkFile)).use { it.write(reversedBytes) }
                    reversedChunkFiles.add(chunkFile)
                }
            }

            if (reversedChunkFiles.isEmpty()) {
                return ReverseAudioOutcome.UnsupportedDropped("No decodable PCM audio samples found.")
            }

            // Encode reversed PCM chunks sequentially into AAC-LC M4A
            val encFmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channelCount).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, if (channelCount >= 2) 128_000 else 96_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024)
            }
            val enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            encoder = enc
            enc.configure(encFmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            enc.start()

            val mx = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = mx
            var muxTrack = -1
            val info = MediaCodec.BufferInfo()
            val bytesPerFrame = (channelCount * 2).coerceAtLeast(2)
            var totalSamplesFed = 0L

            val drainAac: (Boolean) -> Unit = { eos ->
                while (true) {
                    val outIdx = enc.dequeueOutputBuffer(info, CODEC_TIMEOUT_US)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!eos) break
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                muxTrack = mx.addTrack(enc.outputFormat)
                                mx.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = enc.getOutputBuffer(outIdx)
                            if (outBuf != null && info.size > 0 && muxerStarted &&
                                (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                            ) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                mx.writeSampleData(muxTrack, outBuf, info)
                            }
                            val isEos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            enc.releaseOutputBuffer(outIdx, false)
                            if (isEos) break
                        }
                    }
                }
            }

            val ioBuf = ByteArray(4096)
            for (cFile in reversedChunkFiles) {
                try {
                    BufferedInputStream(FileInputStream(cFile)).use { bis ->
                        while (true) {
                            if (isCancelled()) throw CancellationException("Cancelled during audio encode")
                            val read = bis.read(ioBuf)
                            if (read <= 0) break
                            var offset = 0
                            while (offset < read) {
                                val inIdx = enc.dequeueInputBuffer(CODEC_TIMEOUT_US)
                                if (inIdx >= 0) {
                                    val inBuf = enc.getInputBuffer(inIdx) ?: break
                                    inBuf.clear()
                                    val toCopy = minOf(inBuf.remaining(), read - offset)
                                    val ptsUs = (totalSamplesFed * 1_000_000L) / sampleRate.coerceAtLeast(1)
                                    inBuf.put(ioBuf, offset, toCopy)
                                    enc.queueInputBuffer(inIdx, 0, toCopy, ptsUs, 0)
                                    totalSamplesFed += (toCopy / bytesPerFrame).toLong()
                                    offset += toCopy
                                }
                                drainAac(false)
                            }
                        }
                    }
                } finally {
                    storageGuard.deleteFileTracked(cFile)
                }
            }

            val eosIdx = enc.dequeueInputBuffer(CODEC_TIMEOUT_US)
            if (eosIdx >= 0) {
                val ptsUs = (totalSamplesFed * 1_000_000L) / sampleRate.coerceAtLeast(1)
                enc.queueInputBuffer(eosIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
            drainAac(true)

            val durMs = (totalSamplesFed * 1000L) / sampleRate.coerceAtLeast(1)
            return ReverseAudioOutcome.ReversedPcmToAac(sampleRate, channelCount, durMs)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(REVERSE_TAG, "Audio reverse unsupported/failed, continuing with video only: ${e.message}")
            runCatching { outputFile.delete() }
            return ReverseAudioOutcome.UnsupportedDropped(e.localizedMessage ?: "Audio codec unsupported")
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun remuxTracksToMp4(
        videoMp4: File,
        audioM4a: File?,
        outputMp4: File,
        orientationHintDegrees: Int
    ) {
        val vExt = MediaExtractor()
        val aExt = if (audioM4a != null) MediaExtractor() else null
        var muxer: MediaMuxer? = null
        var started = false
        try {
            vExt.setDataSource(videoMp4.absolutePath)
            val vTrackSrc = findTrackByMimePrefix(vExt, "video/")
                ?: throw IOException("No video track in reversed intermediate MP4.")
            vExt.selectTrack(vTrackSrc)

            val mx = MediaMuxer(outputMp4.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = mx
            mx.setOrientationHint(orientationHintDegrees)
            val vTrackDst = mx.addTrack(vExt.getTrackFormat(vTrackSrc))

            var aTrackSrc = -1
            var aTrackDst = -1
            if (aExt != null && audioM4a != null) {
                aExt.setDataSource(audioM4a.absolutePath)
                aTrackSrc = findTrackByMimePrefix(aExt, "audio/") ?: -1
                if (aTrackSrc >= 0) {
                    aExt.selectTrack(aTrackSrc)
                    aTrackDst = mx.addTrack(aExt.getTrackFormat(aTrackSrc))
                }
            }

            mx.start()
            started = true

            val buf = ByteBuffer.allocate(512 * 1024)
            val info = MediaCodec.BufferInfo()
            while (true) {
                buf.clear()
                val sz = vExt.readSampleData(buf, 0)
                if (sz < 0) break
                info.offset = 0
                info.size = sz
                info.presentationTimeUs = vExt.sampleTime.coerceAtLeast(0L)
                info.flags = vExt.sampleFlags
                mx.writeSampleData(vTrackDst, buf, info)
                vExt.advance()
            }

            if (aExt != null && aTrackSrc >= 0 && aTrackDst >= 0) {
                while (true) {
                    buf.clear()
                    val sz = aExt.readSampleData(buf, 0)
                    if (sz < 0) break
                    info.offset = 0
                    info.size = sz
                    info.presentationTimeUs = aExt.sampleTime.coerceAtLeast(0L)
                    info.flags = aExt.sampleFlags
                    mx.writeSampleData(aTrackDst, buf, info)
                    aExt.advance()
                }
            }
        } finally {
            if (started) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
            runCatching { vExt.release() }
            runCatching { aExt?.release() }
        }
    }

    private fun findTrackByMimePrefix(extractor: MediaExtractor, prefix: String): Int? {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith(prefix)) return i
        }
        return null
    }
}
