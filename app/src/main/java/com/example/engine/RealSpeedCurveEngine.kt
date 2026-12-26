package com.example.engine

import android.content.Context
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
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val SPEED_TAG = "RealSpeedCurveEngine"

/**
 * Explicit, honest audio outcome reported by [RealSpeedCurveEngine].
 * StoryForge never silently claims audio was time-stretched or pitch-preserved when it was dropped or muted.
 */
sealed class SpeedAudioOutcome {
    data class TimeStretchedPcmToAac(
        val sampleRate: Int,
        val channelCount: Int,
        val durationMs: Long,
        val pitchPreserved: Boolean
    ) : SpeedAudioOutcome()

    data object MutedExplicitly : SpeedAudioOutcome()
    data object NoSourceAudio : SpeedAudioOutcome()
    data class UnsupportedDropped(val reason: String) : SpeedAudioOutcome()

    fun userSummary(): String = when (this) {
        is TimeStretchedPcmToAac -> if (pitchPreserved) {
            "Audio speed-ramped (pitch-preserved OLA→AAC ${sampleRate}Hz ${channelCount}ch)"
        } else {
            "Audio speed-ramped (varispeed resample→AAC ${sampleRate}Hz ${channelCount}ch)"
        }
        MutedExplicitly -> "Audio muted (as requested)"
        NoSourceAudio -> "No source audio track"
        is UnsupportedDropped -> "Audio omitted: $reason"
    }
}

data class SpeedCurveRenderRequest(
    val sourceUri: Uri,
    val outputFile: File,
    val speedCurve: SpeedCurveConfig,
    val startMs: Long = 0L,
    val endMs: Long = -1L,
    val muteAudio: Boolean = false,
    val targetFps: Int = 30,
    val maxTempBytes: Long = DEFAULT_MAX_TEMP_BYTES,
    val maxLongEdge: Int = 1920,
    val targetBitrateBps: Int = 0
) {
    companion object {
        const val DEFAULT_MAX_TEMP_BYTES = 180L * 1024L * 1024L
    }
}

sealed class SpeedCurveRenderResult {
    data class Success(
        val outputFile: File,
        val inputFramesDecoded: Int,
        val outputFramesEncoded: Int,
        val outputDurationMs: Long,
        val width: Int,
        val height: Int,
        val rotationDegrees: Int,
        val audioOutcome: SpeedAudioOutcome,
        val tempBytesPeak: Long
    ) : SpeedCurveRenderResult()

    data class Cancelled(
        val message: String = "Speed-ramp render cancelled. Temporary files were cleaned up."
    ) : SpeedCurveRenderResult()

    data class Failed(
        val message: String,
        val cause: Throwable? = null
    ) : SpeedCurveRenderResult()
}

/**
 * Pure frame scheduler handling VFR inputs, slow-motion frame repetition, fast-motion skipping,
 * and strictly monotonic presentation timestamps on a target output frame grid.
 */
class VariableSpeedFrameScheduler(
    private val timeMap: SpeedTimeMap,
    private val clipStartUs: Long,
    targetFps: Int = 30
) {
    private val safeFps = targetFps.coerceIn(15, 60)
    private val outputFrameIntervalUs = (1_000_000.0 / safeFps).toLong().coerceAtLeast(16_666L)
    private var nextGridPtsUs = 0L
    private var lastEmittedPtsUs = -1L
    private val maxOutputPtsUs = max(outputFrameIntervalUs, timeMap.totalOutputDurationUs)

    /**
     * For a decoded source frame at [sourcePtsUs] and its known span until the next source frame
     * (or clip end) [sourceDurationUs], returns zero or more strictly monotonic output timestamps
     * where this frame should be placed on the output video track.
     */
    fun scheduleFrameOutputs(sourcePtsUs: Long, sourceDurationUs: Long): List<Long> {
        val relStartUs = (sourcePtsUs - clipStartUs).coerceAtLeast(0L)
        val relEndUs = (relStartUs + sourceDurationUs.coerceAtLeast(1_000L))
        val outStartUs = timeMap.sourceToOutputUs(relStartUs)
        val outEndUs = max(outStartUs, timeMap.sourceToOutputUs(relEndUs))

        // Fast-motion drop: if this source frame finishes before our next output slot, skip it
        if (outEndUs < nextGridPtsUs && lastEmittedPtsUs >= 0L) {
            return emptyList()
        }

        val emitted = mutableListOf<Long>()
        // Safety cap prevents a single corrupt VFR gap from stalling encoding forever
        var safetyRepeatCap = 0
        while (nextGridPtsUs <= outEndUs && nextGridPtsUs <= maxOutputPtsUs + outputFrameIntervalUs && safetyRepeatCap < 180) {
            val pts = if (lastEmittedPtsUs < 0L) {
                0L
            } else {
                max(lastEmittedPtsUs + 1L, nextGridPtsUs)
            }
            emitted.add(pts)
            lastEmittedPtsUs = pts
            nextGridPtsUs = pts + outputFrameIntervalUs
            safetyRepeatCap++
        }

        // Guarantee the very first valid frame is always emitted
        if (lastEmittedPtsUs < 0L) {
            emitted.add(0L)
            lastEmittedPtsUs = 0L
            nextGridPtsUs = outputFrameIntervalUs
        }

        return emitted
    }
}

/**
 * Pure PCM-16 interleaved variable-speed audio processor supporting:
 * - Pitch-preserving Hann-windowed overlap-add (OLA) grain stretching
 * - Varispeed linear resampling (pitch follows speed curve)
 *
 * Reads directly from a raw PCM file on disk via [RandomAccessFile] so long audio tracks
 * never need to be loaded into heap RAM simultaneously.
 */
object VariableSpeedPcmProcessor {

    /**
     * In-memory helper primarily for unit testing and short audio buffers.
     */
    fun processPcm16InMemory(
        sourcePcm: ByteArray,
        sampleRate: Int,
        channelCount: Int,
        timeMap: SpeedTimeMap,
        preservePitch: Boolean
    ): ByteArray {
        val safeChannels = channelCount.coerceAtLeast(1)
        val bytesPerFrame = safeChannels * 2
        val totalSrcFrames = sourcePcm.size / bytesPerFrame
        if (totalSrcFrames <= 1) return ByteArray(0)

        val totalOutFrames = ((timeMap.totalOutputDurationUs.toDouble() / 1_000_000.0) * sampleRate)
            .toInt()
            .coerceAtLeast(1)

        val outBytes = ByteArray(totalOutFrames * bytesPerFrame)
        val srcBuf = ByteBuffer.wrap(sourcePcm).order(ByteOrder.LITTLE_ENDIAN)
        val dstBuf = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)

        fun readSample(frameIdx: Int, ch: Int): Float {
            val clamped = frameIdx.coerceIn(0, totalSrcFrames - 1)
            return srcBuf.getShort(clamped * bytesPerFrame + ch * 2).toFloat()
        }

        fun writeSample(frameIdx: Int, ch: Int, value: Float) {
            val s = value.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            dstBuf.putShort(frameIdx * bytesPerFrame + ch * 2, s)
        }

        if (!preservePitch) {
            for (outIdx in 0 until totalOutFrames) {
                val outUs = ((outIdx.toDouble() / sampleRate) * 1_000_000.0).toLong()
                val srcUs = timeMap.outputToSourceUs(outUs)
                val exactSrcFrame = ((srcUs.toDouble() / 1_000_000.0) * sampleRate).coerceIn(0.0, (totalSrcFrames - 1).toDouble())
                val f0 = exactSrcFrame.toInt()
                val f1 = min(f0 + 1, totalSrcFrames - 1)
                val frac = (exactSrcFrame - f0).toFloat()
                for (ch in 0 until safeChannels) {
                    val v = readSample(f0, ch) * (1f - frac) + readSample(f1, ch) * frac
                    writeSample(outIdx, ch, v)
                }
            }
            return outBytes
        }

        // Hann-windowed 50% Overlap-Add (OLA) grain time-stretcher (preserves pitch across speed ramps)
        val grainSize = ((sampleRate * 0.032).toInt().coerceIn(256, 2048)) and 0xFFFE
        val hopSize = grainSize / 2
        val window = FloatArray(grainSize) { i ->
            (0.5 * (1.0 - cos(2.0 * PI * i / (grainSize - 1)))).toFloat()
        }
        val accum = FloatArray(totalOutFrames * safeChannels)
        val weight = FloatArray(totalOutFrames)

        var outPos = 0
        while (outPos < totalOutFrames) {
            val centerOutUs = (((outPos + hopSize).toDouble() / sampleRate) * 1_000_000.0).toLong()
            val srcCenterUs = timeMap.outputToSourceUs(centerOutUs)
            val srcStartFrame = (((srcCenterUs.toDouble() / 1_000_000.0) * sampleRate).toInt() - hopSize)
                .coerceIn(0, max(0, totalSrcFrames - 1))

            for (i in 0 until grainSize) {
                val dstIdx = outPos + i
                if (dstIdx >= totalOutFrames) break
                val srcIdx = (srcStartFrame + i).coerceIn(0, totalSrcFrames - 1)
                val w = window[i]
                weight[dstIdx] += w
                for (ch in 0 until safeChannels) {
                    accum[dstIdx * safeChannels + ch] += readSample(srcIdx, ch) * w
                }
            }
            outPos += hopSize
        }

        for (outIdx in 0 until totalOutFrames) {
            val w = weight[outIdx].coerceAtLeast(1e-4f)
            for (ch in 0 until safeChannels) {
                writeSample(outIdx, ch, accum[outIdx * safeChannels + ch] / w)
            }
        }
        return outBytes
    }

    /**
     * Streaming disk-backed variable-speed PCM-16 processor for long videos.
     * Emits sequential output blocks to [onOutputChunk] without loading the whole track in RAM.
     */
    fun streamProcessPcmFile(
        srcPcmFile: File,
        sampleRate: Int,
        channelCount: Int,
        timeMap: SpeedTimeMap,
        preservePitch: Boolean,
        isCancelled: () -> Boolean,
        onOutputChunk: (chunkBytes: ByteArray, chunkPtsUs: Long) -> Unit
    ) {
        val safeChannels = channelCount.coerceAtLeast(1)
        val bytesPerFrame = safeChannels * 2
        val totalSrcFrames = (srcPcmFile.length() / bytesPerFrame).toInt()
        if (totalSrcFrames <= 1) return

        val totalOutFrames = ((timeMap.totalOutputDurationUs.toDouble() / 1_000_000.0) * sampleRate)
            .toInt()
            .coerceAtLeast(1)

        RandomAccessFile(srcPcmFile, "r").use { raf ->
            val frameReadBuf = ByteArray(bytesPerFrame)
            val bb = ByteBuffer.wrap(frameReadBuf).order(ByteOrder.LITTLE_ENDIAN)

            fun readSrcFrameInto(srcFrameIdx: Int, dst: ShortArray) {
                val clamped = srcFrameIdx.coerceIn(0, totalSrcFrames - 1)
                raf.seek(clamped.toLong() * bytesPerFrame)
                val read = raf.read(frameReadBuf)
                if (read < bytesPerFrame) {
                    for (ch in 0 until safeChannels) dst[ch] = 0
                } else {
                    for (ch in 0 until safeChannels) dst[ch] = bb.getShort(ch * 2)
                }
            }

            if (!preservePitch) {
                val blockFrames = 1024
                val f0Samples = ShortArray(safeChannels)
                val f1Samples = ShortArray(safeChannels)
                val outBuf = ByteBuffer.allocate(blockFrames * bytesPerFrame).order(ByteOrder.LITTLE_ENDIAN)
                var outIdx = 0
                while (outIdx < totalOutFrames) {
                    if (isCancelled()) throw CancellationException("Cancelled during audio resample")
                    val count = min(blockFrames, totalOutFrames - outIdx)
                    outBuf.clear()
                    val chunkStartPtsUs = ((outIdx.toDouble() / sampleRate) * 1_000_000.0).toLong()
                    for (k in 0 until count) {
                        val curOut = outIdx + k
                        val outUs = ((curOut.toDouble() / sampleRate) * 1_000_000.0).toLong()
                        val srcUs = timeMap.outputToSourceUs(outUs)
                        val exact = ((srcUs.toDouble() / 1_000_000.0) * sampleRate).coerceIn(0.0, (totalSrcFrames - 1).toDouble())
                        val f0 = exact.toInt()
                        val f1 = min(f0 + 1, totalSrcFrames - 1)
                        val frac = (exact - f0).toFloat()
                        readSrcFrameInto(f0, f0Samples)
                        readSrcFrameInto(f1, f1Samples)
                        for (ch in 0 until safeChannels) {
                            val v = (f0Samples[ch] * (1f - frac) + f1Samples[ch] * frac)
                                .roundToInt()
                                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                .toShort()
                            outBuf.putShort(v)
                        }
                    }
                    val bytes = ByteArray(count * bytesPerFrame)
                    outBuf.flip()
                    outBuf.get(bytes)
                    onOutputChunk(bytes, chunkStartPtsUs)
                    outIdx += count
                }
                return
            }

            // Streaming 50% Hann-windowed OLA stretcher using only 2 hop buffers in RAM!
            val grainSize = ((sampleRate * 0.032).toInt().coerceIn(256, 2048)) and 0xFFFE
            val hopSize = grainSize / 2
            val window = FloatArray(grainSize) { i ->
                (0.5 * (1.0 - cos(2.0 * PI * i / (grainSize - 1)))).toFloat()
            }
            val grainReadBytes = ByteArray(grainSize * bytesPerFrame)
            val grainBb = ByteBuffer.wrap(grainReadBytes).order(ByteOrder.LITTLE_ENDIAN)

            val prevTail = FloatArray(hopSize * safeChannels)
            val prevWeight = FloatArray(hopSize)
            val curOutBytes = ByteArray(hopSize * bytesPerFrame)
            val curOutBb = ByteBuffer.wrap(curOutBytes).order(ByteOrder.LITTLE_ENDIAN)

            var outPos = 0
            while (outPos < totalOutFrames) {
                if (isCancelled()) throw CancellationException("Cancelled during pitch-preserved audio stretch")
                val emitFrames = min(hopSize, totalOutFrames - outPos)
                val centerOutUs = (((outPos + hopSize).toDouble() / sampleRate) * 1_000_000.0).toLong()
                val srcCenterUs = timeMap.outputToSourceUs(centerOutUs)
                val srcStartFrame = (((srcCenterUs.toDouble() / 1_000_000.0) * sampleRate).toInt() - hopSize)
                    .coerceIn(0, max(0, totalSrcFrames - 1))

                val availFrames = min(grainSize, totalSrcFrames - srcStartFrame)
                raf.seek(srcStartFrame.toLong() * bytesPerFrame)
                val bytesToRead = availFrames * bytesPerFrame
                var totalRead = 0
                while (totalRead < bytesToRead) {
                    val r = raf.read(grainReadBytes, totalRead, bytesToRead - totalRead)
                    if (r <= 0) break
                    totalRead += r
                }
                val validFrames = totalRead / bytesPerFrame

                // First half overlaps with previous tail and emits immediately
                curOutBb.clear()
                val chunkPtsUs = ((outPos.toDouble() / sampleRate) * 1_000_000.0).toLong()
                for (i in 0 until emitFrames) {
                    val wCur = window[i]
                    val wTotal = (prevWeight[i] + wCur).coerceAtLeast(1e-4f)
                    for (ch in 0 until safeChannels) {
                        val curSample = if (i < validFrames) {
                            grainBb.getShort(i * bytesPerFrame + ch * 2).toFloat()
                        } else {
                            0f
                        }
                        val mixed = (prevTail[i * safeChannels + ch] + curSample * wCur) / wTotal
                        val s = mixed.roundToInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            .toShort()
                        curOutBb.putShort(s)
                    }
                }
                val outSlice = if (emitFrames == hopSize) {
                    curOutBytes.copyOf()
                } else {
                    curOutBytes.copyOf(emitFrames * bytesPerFrame)
                }
                onOutputChunk(outSlice, chunkPtsUs)

                // Store second half into rolling tail buffer for next hop
                for (i in 0 until hopSize) {
                    val srcIdx = hopSize + i
                    val w = window[srcIdx]
                    prevWeight[i] = w
                    for (ch in 0 until safeChannels) {
                        val curSample = if (srcIdx < validFrames) {
                            grainBb.getShort(srcIdx * bytesPerFrame + ch * 2).toFloat()
                        } else {
                            0f
                        }
                        prevTail[i * safeChannels + ch] = curSample * w
                    }
                }
                outPos += emitFrames
            }
        }
    }
}

/**
 * Genuine streaming variable-speed video & audio rendering engine built strictly on Android SDK APIs:
 * `MediaExtractor` + `MediaCodec` + `MediaMuxer` (zero new dependencies, zero fake metadata flags).
 */
object RealSpeedCurveEngine {

    private const val CODEC_TIMEOUT_US = 10_000L

    private data class SourceMeta(
        val width: Int,
        val height: Int,
        val durationMs: Long,
        val rotationDegrees: Int,
        val hasAudio: Boolean
    )

    private data class VideoPassResult(
        val inputFramesDecoded: Int,
        val outputFramesEncoded: Int,
        val errorMessage: String? = null
    )

    suspend fun renderVariableSpeedClip(
        context: Context,
        request: SpeedCurveRenderRequest,
        isCancelled: () -> Boolean = { false },
        onProgress: (percent: Int, statusMessage: String) -> Unit = { _, _ -> }
    ): SpeedCurveRenderResult = withContext(Dispatchers.IO) {
        val sessionId = UUID.randomUUID().toString().take(8)
        val tempRoot = File(context.cacheDir, "speed_tmp_$sessionId")
        val storageGuard = ReverseTempStorageGuard(tempRoot, request.maxTempBytes)
        val tempVideoOnly = File(tempRoot, "speed_video_only.mp4")
        val tempAudioOnly = File(tempRoot, "speed_audio_only.m4a")
        val tempRawPcm = File(tempRoot, "speed_src_audio.pcm")

        try {
            if (isCancelled()) return@withContext SpeedCurveRenderResult.Cancelled()
            request.outputFile.parentFile?.mkdirs()
            if (request.outputFile.exists()) request.outputFile.delete()

            onProgress(2, "Inspecting source video for speed-ramp render...")
            val meta = probeSourceMetadata(context, request.sourceUri)
                ?: return@withContext SpeedCurveRenderResult.Failed("Source video could not be opened or has no readable video track.")

            val clipStartMs = request.startMs.coerceIn(0L, max(0L, meta.durationMs - 100L))
            val clipEndMs = if (request.endMs > clipStartMs) {
                request.endMs.coerceAtMost(meta.durationMs)
            } else {
                meta.durationMs
            }
            val clipDurationMs = (clipEndMs - clipStartMs).coerceAtLeast(100L)
            val normalizedCurve = SpeedCurveMath.normalizeCurve(request.speedCurve)
            val timeMap = SpeedCurveMath.buildTimeMap(normalizedCurve, clipDurationMs)

            val dims = ReverseVideoGeometry.computeEncoderDimensions(
                sourceWidth = meta.width,
                sourceHeight = meta.height,
                rotationDegrees = meta.rotationDegrees,
                maxLongEdge = request.maxLongEdge
            )
            val bitrateBps = if (request.targetBitrateBps > 0) {
                request.targetBitrateBps
            } else {
                ReverseVideoGeometry.estimateBitrateBps(dims.codedWidth, dims.codedHeight, request.targetFps)
            }

            if (isCancelled()) return@withContext SpeedCurveRenderResult.Cancelled()

            // Pass 1: Stream variable-speed H.264 video-only MP4
            val videoResult = renderVideoTrackToMp4(
                context = context,
                sourceUri = request.sourceUri,
                tempVideoFile = tempVideoOnly,
                clipStartUs = clipStartMs * 1000L,
                clipEndUs = clipEndMs * 1000L,
                timeMap = timeMap,
                dims = dims,
                targetFps = request.targetFps,
                bitrateBps = bitrateBps,
                storageGuard = storageGuard,
                isCancelled = isCancelled,
                onProgress = { pct ->
                    onProgress(
                        (5 + (pct * 0.65f).toInt()).coerceIn(5, 70),
                        "Rendering speed-ramped video frames... $pct%"
                    )
                }
            )
            if (isCancelled()) return@withContext SpeedCurveRenderResult.Cancelled()
            if (videoResult.errorMessage != null || videoResult.outputFramesEncoded == 0) {
                return@withContext SpeedCurveRenderResult.Failed(
                    videoResult.errorMessage ?: "No video frames could be rendered for the requested speed curve."
                )
            }
            storageGuard.recordAdded(tempVideoOnly.length())

            // Pass 2: Audio time-stretching / resampling (explicit & honest)
            val audioOutcome = when {
                request.muteAudio -> SpeedAudioOutcome.MutedExplicitly
                !meta.hasAudio -> SpeedAudioOutcome.NoSourceAudio
                else -> {
                    onProgress(74, "Processing variable-speed audio track...")
                    processAudioTrackToM4a(
                        context = context,
                        sourceUri = request.sourceUri,
                        tempRawPcm = tempRawPcm,
                        tempAudioOut = tempAudioOnly,
                        clipStartUs = clipStartMs * 1000L,
                        clipEndUs = clipEndMs * 1000L,
                        timeMap = timeMap,
                        preservePitch = normalizedCurve.preserveAudioPitch,
                        storageGuard = storageGuard,
                        isCancelled = isCancelled
                    )
                }
            }
            if (isCancelled()) return@withContext SpeedCurveRenderResult.Cancelled()
            storageGuard.deleteFileTracked(tempRawPcm)

            // Pass 3: Losslessly remux video + optional audio into final MP4
            onProgress(88, "Muxing speed-ramped MP4...")
            val remuxError = remuxVideoAndAudio(
                videoOnlyFile = tempVideoOnly,
                audioOnlyFile = tempAudioOnly.takeIf { it.exists() && audioOutcome is SpeedAudioOutcome.TimeStretchedPcmToAac },
                outputFile = request.outputFile,
                orientationDegrees = dims.rotationDegrees
            )
            if (remuxError != null) {
                runCatching { request.outputFile.delete() }
                return@withContext SpeedCurveRenderResult.Failed(remuxError)
            }

            onProgress(95, "Validating rendered speed-ramped MP4...")
            val validation = VideoAssetValidator.validateVideoFile(request.outputFile, autoDeleteIfCorrupt = false)
            if (!validation.isValid) {
                runCatching { request.outputFile.delete() }
                return@withContext SpeedCurveRenderResult.Failed(
                    "Speed-ramped MP4 failed validation: ${validation.errorMessage ?: "Invalid container"}"
                )
            }

            onProgress(100, "Speed-ramped render complete.")
            SpeedCurveRenderResult.Success(
                outputFile = request.outputFile,
                inputFramesDecoded = videoResult.inputFramesDecoded,
                outputFramesEncoded = videoResult.outputFramesEncoded,
                outputDurationMs = validation.durationMs.takeIf { it > 0L } ?: timeMap.totalOutputDurationMs,
                width = dims.codedWidth,
                height = dims.codedHeight,
                rotationDegrees = dims.rotationDegrees,
                audioOutcome = audioOutcome,
                tempBytesPeak = storageGuard.peakBytes
            )
        } catch (_: CancellationException) {
            runCatching { request.outputFile.delete() }
            SpeedCurveRenderResult.Cancelled()
        } catch (e: Exception) {
            Log.e(SPEED_TAG, "renderVariableSpeedClip failed", e)
            runCatching { request.outputFile.delete() }
            SpeedCurveRenderResult.Failed(e.localizedMessage ?: "Variable-speed rendering failed.", e)
        } finally {
            storageGuard.cleanupAll()
        }
    }

    private fun probeSourceMetadata(context: Context, uri: Uri): SourceMeta? {
        val retriever = MediaMetadataRetriever()
        val extractor = MediaExtractor()
        var rotation = 0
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
            if (width <= 0 || height <= 0 || durUs <= 0L) return null
            SourceMeta(width, height, durUs / 1000L, rotation, hasAudio)
        } catch (e: Exception) {
            Log.e(SPEED_TAG, "probeSourceMetadata failed", e)
            null
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun renderVideoTrackToMp4(
        context: Context,
        sourceUri: Uri,
        tempVideoFile: File,
        clipStartUs: Long,
        clipEndUs: Long,
        timeMap: SpeedTimeMap,
        dims: ReverseVideoDimensions,
        targetFps: Int,
        bitrateBps: Int,
        storageGuard: ReverseTempStorageGuard,
        isCancelled: () -> Boolean,
        onProgress: (percent: Int) -> Unit
    ): VideoPassResult {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var muxerTrackIdx = -1
        var decodedFrames = 0
        var encodedFrames = 0

        try {
            extractor.setDataSource(context, sourceUri, null)
            var videoTrackIdx = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/")) {
                    videoTrackIdx = i
                    inputFormat = fmt
                    break
                }
            }
            if (videoTrackIdx < 0 || inputFormat == null) {
                return VideoPassResult(0, 0, "No video track found in source.")
            }
            extractor.selectTrack(videoTrackIdx)
            val inputMime = inputFormat.getString(MediaFormat.KEY_MIME)
                ?: return VideoPassResult(0, 0, "Unknown source video MIME type.")

            inputFormat.setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
            )
            decoder = MediaCodec.createDecoderByType(inputMime)
            decoder.configure(inputFormat, null, null, 0)
            decoder.start()

            val encoderFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, dims.codedWidth, dims.codedHeight).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps)
                setInteger(MediaFormat.KEY_FRAME_RATE, targetFps.coerceIn(15, 60))
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(encoderFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            muxer = MediaMuxer(tempVideoFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val encInfo = MediaCodec.BufferInfo()
            val decInfo = MediaCodec.BufferInfo()

            fun drainEncoder(eos: Boolean) {
                var eosQueued = !eos
                var eosRetries = 0
                while (true) {
                    if (!eosQueued) {
                        val inIdx = encoder!!.dequeueInputBuffer(CODEC_TIMEOUT_US)
                        if (inIdx >= 0) {
                            encoder!!.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            eosQueued = true
                        } else if (++eosRetries > 50) {
                            eosQueued = true
                        }
                    }

                    val outIdx = encoder!!.dequeueOutputBuffer(encInfo, CODEC_TIMEOUT_US)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                muxerTrackIdx = muxer!!.addTrack(encoder!!.outputFormat)
                                muxer!!.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = encoder!!.getOutputBuffer(outIdx)
                            if (outBuf != null && (encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && encInfo.size > 0 && muxerStarted) {
                                outBuf.position(encInfo.offset)
                                outBuf.limit(encInfo.offset + encInfo.size)
                                muxer!!.writeSampleData(muxerTrackIdx, outBuf, encInfo)
                            }
                            encoder!!.releaseOutputBuffer(outIdx, false)
                            if ((encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (eosQueued && !eos) break
                            if (eosQueued && ++eosRetries > 50) break
                        }
                    }
                }
            }

            fun feedI420Frame(i420: ByteArray, ptsUs: Long) {
                var retries = 0
                while (retries < 25) {
                    if (isCancelled()) throw CancellationException("Cancelled during speed frame encode")
                    val inIdx = encoder!!.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = encoder!!.getInputBuffer(inIdx) ?: return
                        inBuf.clear()
                        val copyLen = min(inBuf.remaining(), i420.size)
                        inBuf.put(i420, 0, copyLen)
                        encoder!!.queueInputBuffer(inIdx, 0, copyLen, ptsUs, 0)
                        encodedFrames++
                        drainEncoder(false)
                        return
                    }
                    drainEncoder(false)
                    retries++
                }
            }

            val scheduler = VariableSpeedFrameScheduler(timeMap, clipStartUs, targetFps)
            extractor.seekTo(clipStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            var inputDone = false
            var outputDone = false
            var pendingPtsUs = -1L
            var pendingI420: ByteArray? = null
            val clipSpanUs = max(1L, clipEndUs - clipStartUs)
            val fallbackSrcStepUs = (1_000_000.0 / targetFps.coerceIn(15, 60)).toLong()

            while (!outputDone) {
                if (isCancelled()) throw CancellationException("Cancelled during speed video decode")

                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            val samplePts = extractor.sampleTime
                            if (sampleSize < 0 || samplePts > clipEndUs + 250_000L) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(inIdx, 0, sampleSize, samplePts, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(decInfo, CODEC_TIMEOUT_US)
                if (outIdx >= 0) {
                    val isEos = (decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    if (decInfo.size > 0 && decInfo.presentationTimeUs in clipStartUs..clipEndUs) {
                        val image = decoder.getOutputImage(outIdx)
                        if (image != null) {
                            val curPtsUs = decInfo.presentationTimeUs
                            val curI420 = extractScaledI420(image, dims.codedWidth, dims.codedHeight)
                            image.close()
                            decodedFrames++

                            // Emit previous pending frame using real VFR duration to current frame
                            if (pendingI420 != null && pendingPtsUs >= 0L) {
                                val srcSpanUs = max(1_000L, curPtsUs - pendingPtsUs)
                                val scheduledPtsList = scheduler.scheduleFrameOutputs(pendingPtsUs, srcSpanUs)
                                for (outPts in scheduledPtsList) {
                                    feedI420Frame(pendingI420, outPts)
                                }
                            }
                            pendingPtsUs = curPtsUs
                            pendingI420 = curI420

                            val pct = (((curPtsUs - clipStartUs).toDouble() / clipSpanUs.toDouble()) * 100.0)
                                .toInt()
                                .coerceIn(0, 99)
                            onProgress(pct)
                        }
                    }
                    decoder.releaseOutputBuffer(outIdx, false)
                    if (isEos) outputDone = true
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                    outputDone = true
                }
            }

            // Flush final pending decoded frame
            if (pendingI420 != null && pendingPtsUs >= 0L) {
                val tailSpanUs = max(fallbackSrcStepUs, clipEndUs - pendingPtsUs)
                for (outPts in scheduler.scheduleFrameOutputs(pendingPtsUs, tailSpanUs)) {
                    feedI420Frame(pendingI420, outPts)
                }
            }

            if (encodedFrames > 0) {
                drainEncoder(true)
            }
            // Temp storage sanity check after video pass (already written; enforce limit cleanly)
            if (tempVideoFile.length() > storageGuard.maxTempBytes) {
                throw IOException("Speed-ramp temporary video exceeded storage limit.")
            }

            return VideoPassResult(decodedFrames, encodedFrames)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(SPEED_TAG, "renderVideoTrackToMp4 failed", e)
            return VideoPassResult(decodedFrames, encodedFrames, e.localizedMessage ?: "Variable-speed video encode failed.")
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

    private fun processAudioTrackToM4a(
        context: Context,
        sourceUri: Uri,
        tempRawPcm: File,
        tempAudioOut: File,
        clipStartUs: Long,
        clipEndUs: Long,
        timeMap: SpeedTimeMap,
        preservePitch: Boolean,
        storageGuard: ReverseTempStorageGuard,
        isCancelled: () -> Boolean
    ): SpeedAudioOutcome {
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
            if (audioTrackIdx < 0 || audioFmt == null) return SpeedAudioOutcome.NoSourceAudio

            val mime = audioFmt.getString(MediaFormat.KEY_MIME)
                ?: return SpeedAudioOutcome.UnsupportedDropped("Unknown audio MIME type.")
            val sampleRate = if (audioFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) audioFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44_100
            val channelCount = if (audioFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) audioFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
            if (channelCount !in 1..2 || sampleRate !in 8_000..96_000) {
                return SpeedAudioOutcome.UnsupportedDropped("Unsupported channel layout ($channelCount ch / ${sampleRate}Hz).")
            }

            // Decode source audio slice directly to bounded temp PCM-16 file
            extractor.selectTrack(audioTrackIdx)
            extractor.seekTo(clipStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            decoder = MediaCodec.createDecoderByType(mime)
            decoder.configure(audioFmt, null, null, 0)
            decoder.start()

            val decInfo = MediaCodec.BufferInfo()
            var decInputDone = false
            var decOutputDone = false
            var writtenBytes = 0L
            FileOutputStream(tempRawPcm).use { fos ->
                while (!decOutputDone) {
                    if (isCancelled()) throw CancellationException("Cancelled during audio decode")
                    if (!decInputDone) {
                        val inIdx = decoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                        if (inIdx >= 0) {
                            val inBuf = decoder.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                val size = extractor.readSampleData(inBuf, 0)
                                val pts = extractor.sampleTime
                                if (size < 0 || pts > clipEndUs + 200_000L) {
                                    decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    decInputDone = true
                                } else {
                                    decoder.queueInputBuffer(inIdx, 0, size, pts, 0)
                                    extractor.advance()
                                }
                            }
                        }
                    }

                    val outIdx = decoder.dequeueOutputBuffer(decInfo, CODEC_TIMEOUT_US)
                    if (outIdx >= 0) {
                        val isEos = (decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        if (decInfo.size > 0 && decInfo.presentationTimeUs in clipStartUs..clipEndUs) {
                            val outBuf = decoder.getOutputBuffer(outIdx)
                            if (outBuf != null) {
                                storageGuard.recordAdded(decInfo.size.toLong())
                                val chunk = ByteArray(decInfo.size)
                                outBuf.position(decInfo.offset)
                                outBuf.limit(decInfo.offset + decInfo.size)
                                outBuf.get(chunk)
                                fos.write(chunk)
                                writtenBytes += chunk.size
                            }
                        }
                        decoder.releaseOutputBuffer(outIdx, false)
                        if (isEos) decOutputDone = true
                    } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && decInputDone) {
                        decOutputDone = true
                    }
                }
            }
            runCatching { decoder.stop() }
            runCatching { decoder.release() }
            decoder = null

            if (writtenBytes < channelCount * 2L * 4L) {
                return SpeedAudioOutcome.UnsupportedDropped("Decoded audio slice was empty.")
            }

            // Encode variable-speed PCM-16 chunks straight into AAC-LC M4A
            val aacFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channelCount).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, if (channelCount == 2) 128_000 else 96_000)
            }
            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            encoder.configure(aacFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()
            muxer = MediaMuxer(tempAudioOut.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var audioMuxTrack = -1
            val encInfo = MediaCodec.BufferInfo()

            fun drainAudioEncoder(eos: Boolean) {
                var eosQueued = !eos
                var retries = 0
                while (true) {
                    if (!eosQueued) {
                        val idx = encoder!!.dequeueInputBuffer(CODEC_TIMEOUT_US)
                        if (idx >= 0) {
                            encoder!!.queueInputBuffer(idx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            eosQueued = true
                        } else if (++retries > 50) {
                            eosQueued = true
                        }
                    }
                    val outIdx = encoder!!.dequeueOutputBuffer(encInfo, CODEC_TIMEOUT_US)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                audioMuxTrack = muxer!!.addTrack(encoder!!.outputFormat)
                                muxer!!.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = encoder!!.getOutputBuffer(outIdx)
                            if (outBuf != null && (encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && encInfo.size > 0 && muxerStarted) {
                                outBuf.position(encInfo.offset)
                                outBuf.limit(encInfo.offset + encInfo.size)
                                muxer!!.writeSampleData(audioMuxTrack, outBuf, encInfo)
                            }
                            encoder!!.releaseOutputBuffer(outIdx, false)
                            if ((encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (eosQueued && !eos) break
                            if (eosQueued && ++retries > 50) break
                        }
                    }
                }
            }

            VariableSpeedPcmProcessor.streamProcessPcmFile(
                srcPcmFile = tempRawPcm,
                sampleRate = sampleRate,
                channelCount = channelCount,
                timeMap = timeMap,
                preservePitch = preservePitch,
                isCancelled = isCancelled,
                onOutputChunk = { bytes, ptsUs ->
                    var offset = 0
                    val bytesPerFrame = channelCount * 2
                    while (offset < bytes.size) {
                        val inIdx = encoder!!.dequeueInputBuffer(CODEC_TIMEOUT_US)
                        if (inIdx >= 0) {
                            val inBuf = encoder!!.getInputBuffer(inIdx) ?: break
                            inBuf.clear()
                            val chunkSize = min(inBuf.remaining(), bytes.size - offset)
                            inBuf.put(bytes, offset, chunkSize)
                            val chunkPtsUs = ptsUs + (((offset / bytesPerFrame).toDouble() / sampleRate) * 1_000_000.0).toLong()
                            encoder!!.queueInputBuffer(inIdx, 0, chunkSize, chunkPtsUs, 0)
                            offset += chunkSize
                        }
                        drainAudioEncoder(false)
                    }
                }
            )
            drainAudioEncoder(true)

            return SpeedAudioOutcome.TimeStretchedPcmToAac(
                sampleRate = sampleRate,
                channelCount = channelCount,
                durationMs = timeMap.totalOutputDurationMs,
                pitchPreserved = preservePitch
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(SPEED_TAG, "Audio speed-ramp skipped honestly: ${e.message}")
            runCatching { if (tempAudioOut.exists()) tempAudioOut.delete() }
            return SpeedAudioOutcome.UnsupportedDropped(e.localizedMessage ?: "Audio codec not supported for variable speed.")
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

        // Copy Y plane
        var dstPos = 0
        for (y in 0 until dstH) {
            val srcY = (y * srcH) / dstH
            val rowOff = srcY * yRowStride
            for (x in 0 until dstW) {
                val srcX = (x * srcW) / dstW
                out[dstPos++] = yBuf.get(rowOff + srcX * yPixStride)
            }
        }

        // Copy U and V planes (4:2:0)
        val chromaW = dstW / 2
        val chromaH = dstH / 2
        val srcChromaW = (srcW / 2).coerceAtLeast(1)
        val srcChromaH = (srcH / 2).coerceAtLeast(1)

        val uBase = dstW * dstH
        val vBase = uBase + chromaW * chromaH
        var uDst = uBase
        var vDst = vBase
        for (cy in 0 until chromaH) {
            val srcCy = (cy * srcChromaH) / chromaH
            val uRowOff = srcCy * uRowStride
            val vRowOff = srcCy * vRowStride
            for (cx in 0 until chromaW) {
                val srcCx = (cx * srcChromaW) / chromaW
                out[uDst++] = uBuf.get(uRowOff + srcCx * uPixStride)
                out[vDst++] = vBuf.get(vRowOff + srcCx * vPixStride)
            }
        }
        return out
    }

    private fun remuxVideoAndAudio(
        videoOnlyFile: File,
        audioOnlyFile: File?,
        outputFile: File,
        orientationDegrees: Int
    ): String? {
        val videoEx = MediaExtractor()
        val audioEx = if (audioOnlyFile != null) MediaExtractor() else null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        return try {
            videoEx.setDataSource(videoOnlyFile.absolutePath)
            val vTrack = (0 until videoEx.trackCount).firstOrNull {
                videoEx.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: return "Rendered video-only file has no video track."

            videoEx.selectTrack(vTrack)
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer.setOrientationHint(orientationDegrees)
            val muxVideoIdx = muxer.addTrack(videoEx.getTrackFormat(vTrack))

            var muxAudioIdx = -1
            if (audioEx != null && audioOnlyFile != null) {
                audioEx.setDataSource(audioOnlyFile.absolutePath)
                val aTrack = (0 until audioEx.trackCount).firstOrNull {
                    audioEx.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
                }
                if (aTrack != null) {
                    audioEx.selectTrack(aTrack)
                    muxAudioIdx = muxer.addTrack(audioEx.getTrackFormat(aTrack))
                }
            }

            muxer.start()
            muxerStarted = true
            val buf = ByteBuffer.allocate(1024 * 1024)
            val info = MediaCodec.BufferInfo()

            // Copy video samples
            while (true) {
                buf.clear()
                val size = videoEx.readSampleData(buf, 0)
                if (size < 0) break
                info.offset = 0
                info.size = size
                info.presentationTimeUs = videoEx.sampleTime
                info.flags = if ((videoEx.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                muxer.writeSampleData(muxVideoIdx, buf, info)
                videoEx.advance()
            }

            // Copy audio samples if present
            if (audioEx != null && muxAudioIdx >= 0) {
                while (true) {
                    buf.clear()
                    val size = audioEx.readSampleData(buf, 0)
                    if (size < 0) break
                    info.offset = 0
                    info.size = size
                    info.presentationTimeUs = audioEx.sampleTime
                    info.flags = if ((audioEx.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                    muxer.writeSampleData(muxAudioIdx, buf, info)
                    audioEx.advance()
                }
            }
            null
        } catch (e: Exception) {
            Log.e(SPEED_TAG, "remuxVideoAndAudio failed", e)
            e.localizedMessage ?: "Failed to mux speed-ramped MP4."
        } finally {
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { videoEx.release() }
            runCatching { audioEx?.release() }
        }
    }
}
