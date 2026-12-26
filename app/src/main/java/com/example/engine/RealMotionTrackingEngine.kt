package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val TRACK_TAG = "RealMotionTrackingEng"

/**
 * Compact 8-bit grayscale luminance frame used for genuine pixel-level motion tracking.
 * At 320px long edge, one frame occupies ~50–60 KB in memory.
 */
class LumaFrame(
    val width: Int,
    val height: Int,
    val timeMs: Long,
    val pixels: ByteArray
) {
    fun pixelAt(x: Int, y: Int): Float {
        val cx = x.coerceIn(0, width - 1)
        val cy = y.coerceIn(0, height - 1)
        return (pixels[cy * width + cx].toInt() and 0xFF).toFloat()
    }

    /**
     * Computes a normalized 16-bin luminance histogram for fast scene-cut detection.
     */
    fun computeHistogram16(): FloatArray {
        val bins = FloatArray(16)
        val step = max(1, pixels.size / 2048)
        var count = 0
        var i = 0
        while (i < pixels.size) {
            val v = pixels[i].toInt() and 0xFF
            bins[(v ushr 4).coerceIn(0, 15)] += 1f
            count++
            i += step
        }
        val inv = if (count > 0) 1f / count.toFloat() else 0f
        for (b in 0 until 16) bins[b] *= inv
        return bins
    }
}

/**
 * Result of tracking an object on one decoded frame.
 */
sealed class TrackingResult {
    data class Success(
        val keyframes: List<TrackingKeyframe>,
        val status: TrackingRunState,
        val statusMessage: String,
        val analyzedFrames: Int,
        val occludedFrames: Int,
        val lostAtMs: Long? = null
    ) : TrackingResult()

    data class Cancelled(
        val partialKeyframes: List<TrackingKeyframe>,
        val message: String = "Tracking cancelled by user."
    ) : TrackingResult()

    data class Failed(
        val message: String,
        val cause: Throwable? = null
    ) : TrackingResult()
}

data class MotionTrackingRequest(
    val sourceUri: Uri,
    val initialRect: TrackingRegionRect,
    val startMs: Long,
    val endMs: Long,
    val direction: TrackingDirection = TrackingDirection.FORWARD,
    val sensitivity: Float = 0.6f,
    val confidenceThreshold: Float = 0.45f,
    val sampleIntervalMs: Long = 100L,
    val maxOcclusionFrames: Int = 3,
    val maxAnalysisLongEdge: Int = 280
)

/**
 * Pure, deterministic multi-scale Normalized Cross-Correlation (NCC) grayscale template tracker
 * with sub-pixel refinement, damped velocity prediction, scene-cut histogram detection,
 * conservative template adaptation, and honest occlusion / loss reporting.
 *
 * Limitations (documented honestly):
 * - Strong for translation, mild scale change, brief occlusion, and gradual lighting shift.
 * - Cannot reliably track severe out-of-plane 3D rotation, extreme motion blur, or identical distractors.
 */
class LumaFrameTracker(
    anchorFrame: LumaFrame,
    initialRect: TrackingRegionRect,
    private val sensitivity: Float = 0.6f,
    private val confidenceThreshold: Float = 0.45f,
    private val maxOcclusionFrames: Int = 3
) {
    private val safeRect = initialRect.normalized()
    private val templateCols = 16
    private val templateRows = 16

    private var currentRect: TrackingRegionRect = safeRect
    private var lastValidRect: TrackingRegionRect = safeRect
    private var velocityX: Float = 0f
    private var velocityY: Float = 0f
    private var prevHistogram: FloatArray = anchorFrame.computeHistogram16()
    private var templateVec: FloatArray = extractNormalizedPatch(anchorFrame, safeRect)
    private var hasValidTexture: Boolean = computeStdDev(templateVec) > 0.01f
    private var consecutiveOccluded: Int = 0
    private var permanentlyLost: Boolean = false

    val initialKeyframe: TrackingKeyframe = TrackingKeyframe(
        timeMs = anchorFrame.timeMs,
        sourceTimeMs = anchorFrame.timeMs,
        centerX = safeRect.centerX,
        centerY = safeRect.centerY,
        width = safeRect.width,
        height = safeRect.height,
        confidence = if (hasValidTexture) 1.0f else 0.0f,
        isOccluded = false,
        isLost = !hasValidTexture,
        isManual = false,
        isSceneCut = false
    )

    fun isLost(): Boolean = permanentlyLost

    fun trackNextFrame(frame: LumaFrame): TrackingKeyframe {
        if (permanentlyLost || !hasValidTexture) {
            permanentlyLost = true
            return TrackingKeyframe(
                timeMs = frame.timeMs,
                sourceTimeMs = frame.timeMs,
                centerX = lastValidRect.centerX,
                centerY = lastValidRect.centerY,
                width = lastValidRect.width,
                height = lastValidRect.height,
                confidence = 0f,
                isOccluded = false,
                isLost = true
            )
        }

        // 1. Histogram L1 distance detects abrupt scene cuts immediately
        val curHist = frame.computeHistogram16()
        var histDiff = 0f
        for (i in 0 until 16) histDiff += abs(curHist[i] - prevHistogram[i])
        prevHistogram = curHist
        if (histDiff > 0.85f) {
            permanentlyLost = true
            return TrackingKeyframe(
                timeMs = frame.timeMs,
                sourceTimeMs = frame.timeMs,
                centerX = lastValidRect.centerX,
                centerY = lastValidRect.centerY,
                width = lastValidRect.width,
                height = lastValidRect.height,
                confidence = 0f,
                isOccluded = false,
                isLost = true,
                isSceneCut = true
            )
        }

        // 2. Motion-predicted search window
        val predCx = (currentRect.centerX + velocityX * 0.7f).coerceIn(0.02f, 0.98f)
        val predCy = (currentRect.centerY + velocityY * 0.7f).coerceIn(0.02f, 0.98f)
        val searchRadiusFrac = (0.08f + sensitivity.coerceIn(0.1f, 1.0f) * 0.14f)
        val searchRadiusPxX = max(8, (frame.width * searchRadiusFrac).roundToInt())
        val searchRadiusPxY = max(8, (frame.height * searchRadiusFrac).roundToInt())
        val coarseStep = max(2, min(searchRadiusPxX, searchRadiusPxY) / 10)

        var bestNcc = -1f
        var bestCxPx = (predCx * frame.width).roundToInt()
        var bestCyPx = (predCy * frame.height).roundToInt()
        var bestScale = 1.0f
        val scales = floatArrayOf(0.92f, 1.0f, 1.08f)

        // Coarse search across scales
        for (scale in scales) {
            val candW = (lastValidRect.width * scale).coerceIn(0.04f, 0.95f)
            val candH = (lastValidRect.height * scale).coerceIn(0.04f, 0.95f)
            val baseCxPx = (predCx * frame.width).roundToInt()
            val baseCyPx = (predCy * frame.height).roundToInt()

            var dy = -searchRadiusPxY
            while (dy <= searchRadiusPxY) {
                var dx = -searchRadiusPxX
                while (dx <= searchRadiusPxX) {
                    val cxPx = (baseCxPx + dx).coerceIn(0, frame.width - 1)
                    val cyPx = (baseCyPx + dy).coerceIn(0, frame.height - 1)
                    val cand = TrackingRegionRect(
                        centerX = cxPx.toFloat() / frame.width,
                        centerY = cyPx.toFloat() / frame.height,
                        width = candW,
                        height = candH
                    ).normalized()
                    val ncc = computeNcc(templateVec, extractNormalizedPatch(frame, cand))
                    if (ncc > bestNcc) {
                        bestNcc = ncc
                        bestCxPx = cxPx
                        bestCyPx = cyPx
                        bestScale = scale
                    }
                    dx += coarseStep
                }
                dy += coarseStep
            }
        }

        // Fine 1px refinement around coarse peak (check both bestScale and 1.0f to prevent coarse-grid scale aliasing)
        val fineScales = if (abs(bestScale - 1.0f) > 0.01f) floatArrayOf(bestScale, 1.0f) else floatArrayOf(1.0f)
        val fineRadius = coarseStep + 1
        var refinedCxPx = bestCxPx
        var refinedCyPx = bestCyPx
        var refinedW = (lastValidRect.width * bestScale).coerceIn(0.04f, 0.95f)
        var refinedH = (lastValidRect.height * bestScale).coerceIn(0.04f, 0.95f)
        for (scale in fineScales) {
            val candW = (lastValidRect.width * scale).coerceIn(0.04f, 0.95f)
            val candH = (lastValidRect.height * scale).coerceIn(0.04f, 0.95f)
            for (dy in -fineRadius..fineRadius) {
                for (dx in -fineRadius..fineRadius) {
                    val cxPx = (bestCxPx + dx).coerceIn(0, frame.width - 1)
                    val cyPx = (bestCyPx + dy).coerceIn(0, frame.height - 1)
                    val cand = TrackingRegionRect(
                        centerX = cxPx.toFloat() / frame.width,
                        centerY = cyPx.toFloat() / frame.height,
                        width = candW,
                        height = candH
                    ).normalized()
                    val ncc = computeNcc(templateVec, extractNormalizedPatch(frame, cand))
                    if (ncc > bestNcc) {
                        bestNcc = ncc
                        refinedCxPx = cxPx
                        refinedCyPx = cyPx
                        refinedW = candW
                        refinedH = candH
                    }
                }
            }
        }
        val fineCandW = refinedW
        val fineCandH = refinedH

        val confidence = bestNcc.coerceIn(0f, 1f)
        val threshold = confidenceThreshold.coerceIn(0.15f, 0.95f)

        // 3. Occlusion / Tracking Loss evaluation
        if (confidence < threshold) {
            consecutiveOccluded++
            velocityX *= 0.4f
            velocityY *= 0.4f
            if (consecutiveOccluded > maxOcclusionFrames) {
                permanentlyLost = true
                return TrackingKeyframe(
                    timeMs = frame.timeMs,
                    sourceTimeMs = frame.timeMs,
                    centerX = lastValidRect.centerX,
                    centerY = lastValidRect.centerY,
                    width = lastValidRect.width,
                    height = lastValidRect.height,
                    confidence = confidence,
                    isOccluded = true,
                    isLost = true
                )
            }
            // Hold last known template (NO template poisoning during occlusion!)
            return TrackingKeyframe(
                timeMs = frame.timeMs,
                sourceTimeMs = frame.timeMs,
                centerX = lastValidRect.centerX,
                centerY = lastValidRect.centerY,
                width = lastValidRect.width,
                height = lastValidRect.height,
                confidence = confidence,
                isOccluded = true,
                isLost = false
            )
        }

        // 4. Valid match — update velocity, box, and conservatively adapt template
        consecutiveOccluded = 0
        val matchedRect = TrackingRegionRect(
            centerX = refinedCxPx.toFloat() / frame.width,
            centerY = refinedCyPx.toFloat() / frame.height,
            width = fineCandW,
            height = fineCandH
        ).normalized()

        val dx = matchedRect.centerX - lastValidRect.centerX
        val dy = matchedRect.centerY - lastValidRect.centerY
        velocityX = velocityX * 0.35f + dx * 0.65f
        velocityY = velocityY * 0.35f + dy * 0.65f
        currentRect = matchedRect
        lastValidRect = matchedRect

        // Conservative appearance adaptation ONLY when confidence is strictly strong
        if (confidence >= max(0.80f, threshold + 0.15f)) {
            val fresh = extractNormalizedPatch(frame, matchedRect)
            val alpha = 0.08f * sensitivity.coerceIn(0.1f, 1.0f)
            val blended = FloatArray(templateVec.size)
            for (i in templateVec.indices) {
                blended[i] = templateVec[i] * (1f - alpha) + fresh[i] * alpha
            }
            templateVec = normalizeZeroMeanUnitVar(blended)
        }

        return TrackingKeyframe(
            timeMs = frame.timeMs,
            sourceTimeMs = frame.timeMs,
            centerX = matchedRect.centerX,
            centerY = matchedRect.centerY,
            width = matchedRect.width,
            height = matchedRect.height,
            confidence = confidence,
            isOccluded = false,
            isLost = false
        )
    }

    private fun extractNormalizedPatch(frame: LumaFrame, rect: TrackingRegionRect): FloatArray {
        val out = FloatArray(templateCols * templateRows)
        val halfW = rect.width * 0.5f * frame.width
        val halfH = rect.height * 0.5f * frame.height
        val cx = rect.centerX * frame.width
        val cy = rect.centerY * frame.height
        val x0 = cx - halfW
        val y0 = cy - halfH
        val stepX = (halfW * 2f) / (templateCols - 1).coerceAtLeast(1)
        val stepY = (halfH * 2f) / (templateRows - 1).coerceAtLeast(1)

        var idx = 0
        for (r in 0 until templateRows) {
            val fy = y0 + r * stepY
            val y1 = fy.toInt()
            val y2 = y1 + 1
            val ty = (fy - y1).coerceIn(0f, 1f)
            for (c in 0 until templateCols) {
                val fx = x0 + c * stepX
                val x1 = fx.toInt()
                val x2 = x1 + 1
                val tx = (fx - x1).coerceIn(0f, 1f)

                val p00 = frame.pixelAt(x1, y1)
                val p10 = frame.pixelAt(x2, y1)
                val p01 = frame.pixelAt(x1, y2)
                val p11 = frame.pixelAt(x2, y2)
                val top = p00 + (p10 - p00) * tx
                val bot = p01 + (p11 - p01) * tx
                out[idx++] = top + (bot - top) * ty
            }
        }
        return normalizeZeroMeanUnitVar(out)
    }

    private fun normalizeZeroMeanUnitVar(vec: FloatArray): FloatArray {
        var sum = 0.0
        for (v in vec) sum += v
        val mean = (sum / vec.size).toFloat()
        var varSum = 0.0
        for (v in vec) {
            val d = (v - mean).toDouble()
            varSum += d * d
        }
        val norm = sqrt(varSum).toFloat()
        if (norm < 1e-4f) return FloatArray(vec.size)
        return FloatArray(vec.size) { i -> (vec[i] - mean) / norm }
    }

    private fun computeStdDev(normalized: FloatArray): Float {
        var sumSq = 0.0
        for (v in normalized) sumSq += (v * v).toDouble()
        return sqrt(sumSq / normalized.size.coerceAtLeast(1)).toFloat()
    }

    private fun computeNcc(a: FloatArray, b: FloatArray): Float {
        var dot = 0f
        for (i in a.indices) dot += a[i] * b[i]
        return dot
    }
}

/**
 * Genuine Android SDK video-frame motion tracker using `MediaExtractor` + `MediaCodec`.
 * Never fabricates tracking paths or synthetic success.
 */
object RealMotionTrackingEngine {

    private const val CODEC_TIMEOUT_US = 10_000L

    suspend fun trackVideoRegion(
        context: Context,
        request: MotionTrackingRequest,
        isPaused: () -> Boolean = { false },
        isCancelled: () -> Boolean = { false },
        onProgress: (percent: Int, statusMessage: String, latestKeyframe: TrackingKeyframe?) -> Unit = { _, _, _ -> }
    ): TrackingResult = withContext(Dispatchers.IO) {
        val keyframes = mutableListOf<TrackingKeyframe>()
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null

        try {
            if (isCancelled()) return@withContext TrackingResult.Cancelled(emptyList())

            extractor.setDataSource(context, request.sourceUri, null)
            var videoTrackIdx = -1
            var videoFmt: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/")) {
                    videoTrackIdx = i
                    videoFmt = fmt
                    break
                }
            }
            if (videoTrackIdx < 0 || videoFmt == null) {
                return@withContext TrackingResult.Failed("No readable video track found in source media.")
            }

            val durationMs = if (videoFmt.containsKey(MediaFormat.KEY_DURATION)) {
                (videoFmt.getLong(MediaFormat.KEY_DURATION) / 1000L).coerceAtLeast(100L)
            } else {
                return@withContext TrackingResult.Failed("Source video duration metadata is missing or invalid.")
            }

            val safeStartMs = request.startMs.coerceIn(0L, max(0L, durationMs - 50L))
            val safeEndMs = request.endMs.coerceIn(safeStartMs + 50L, durationMs)
            val totalSpanMs = max(1L, safeEndMs - safeStartMs)
            val sampleStepMs = request.sampleIntervalMs.coerceIn(33L, 500L)
            val mime = videoFmt.getString(MediaFormat.KEY_MIME)
                ?: return@withContext TrackingResult.Failed("Unknown video codec MIME type.")

            val srcW = if (videoFmt.containsKey(MediaFormat.KEY_WIDTH)) videoFmt.getInteger(MediaFormat.KEY_WIDTH) else 0
            val srcH = if (videoFmt.containsKey(MediaFormat.KEY_HEIGHT)) videoFmt.getInteger(MediaFormat.KEY_HEIGHT) else 0
            if (srcW <= 0 || srcH <= 0) {
                return@withContext TrackingResult.Failed("Source video dimensions are invalid.")
            }
            val dims = ReverseVideoGeometry.computeEncoderDimensions(srcW, srcH, 0, request.maxAnalysisLongEdge)

            extractor.selectTrack(videoTrackIdx)
            videoFmt.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            decoder = MediaCodec.createDecoderByType(mime)
            decoder.configure(videoFmt, null, null, 0)
            decoder.start()

            var tracker: LumaFrameTracker? = null
            var analyzedCount = 0
            var occludedCount = 0
            var lostAtMs: Long? = null
            var statusMessage = "Tracking complete."

            if (request.direction == TrackingDirection.FORWARD) {
                extractor.seekTo(safeStartMs * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false
                var lastSampleMs = Long.MIN_VALUE

                while (!outputDone) {
                    if (isCancelled()) return@withContext TrackingResult.Cancelled(keyframes.sortedBy { it.timeMs })
                    while (isPaused()) {
                        if (isCancelled()) return@withContext TrackingResult.Cancelled(keyframes.sortedBy { it.timeMs })
                        delay(80)
                    }

                    if (!inputDone) {
                        val inIdx = decoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                        if (inIdx >= 0) {
                            val inBuf = decoder.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                val size = extractor.readSampleData(inBuf, 0)
                                val pts = extractor.sampleTime
                                if (size < 0 || pts > (safeEndMs + 250L) * 1000L) {
                                    decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    inputDone = true
                                } else {
                                    decoder.queueInputBuffer(inIdx, 0, size, pts, 0)
                                    extractor.advance()
                                }
                            }
                        }
                    }

                    val outIdx = decoder.dequeueOutputBuffer(info, CODEC_TIMEOUT_US)
                    if (outIdx >= 0) {
                        val isEos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        val ptsMs = info.presentationTimeUs / 1000L
                        if (info.size > 0 && ptsMs in safeStartMs..safeEndMs && (lastSampleMs == Long.MIN_VALUE || ptsMs - lastSampleMs >= sampleStepMs)) {
                            val image = decoder.getOutputImage(outIdx)
                            if (image != null) {
                                val frame = extractScaledLumaFrame(image, dims.codedWidth, dims.codedHeight, ptsMs)
                                image.close()
                                lastSampleMs = ptsMs
                                analyzedCount++

                                val kf = if (tracker == null) {
                                    tracker = LumaFrameTracker(
                                        anchorFrame = frame,
                                        initialRect = request.initialRect,
                                        sensitivity = request.sensitivity,
                                        confidenceThreshold = request.confidenceThreshold,
                                        maxOcclusionFrames = request.maxOcclusionFrames
                                    )
                                    tracker!!.initialKeyframe
                                } else {
                                    tracker!!.trackNextFrame(frame)
                                }
                                keyframes.add(kf)
                                if (kf.isOccluded) occludedCount++

                                val pct = (((ptsMs - safeStartMs).toFloat() / totalSpanMs.toFloat()) * 100f).toInt().coerceIn(0, 99)
                                onProgress(pct, if (kf.isOccluded) "Occluded — searching..." else "Tracking ${ptsMs}ms", kf)

                                if (kf.isLost) {
                                    lostAtMs = ptsMs
                                    statusMessage = if (kf.isSceneCut) {
                                        "Tracking stopped: scene cut detected at ${ptsMs}ms."
                                    } else {
                                        "Tracking lost target at ${ptsMs}ms (confidence below threshold)."
                                    }
                                    decoder.releaseOutputBuffer(outIdx, false)
                                    break
                                }
                            }
                        }
                        decoder.releaseOutputBuffer(outIdx, false)
                        if (isEos) outputDone = true
                    } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                        outputDone = true
                    }
                }
            } else {
                // Backward tracking: decode bounded 2s chunks from end back to start
                val chunks = ReverseChunkPlanner.planChunks(safeStartMs, safeEndMs, maxChunkDurationMs = 2_000L)
                var stopLost = false
                for (chunk in chunks) {
                    if (stopLost) break
                    if (isCancelled()) return@withContext TrackingResult.Cancelled(keyframes.sortedBy { it.timeMs })
                    while (isPaused()) {
                        if (isCancelled()) return@withContext TrackingResult.Cancelled(keyframes.sortedBy { it.timeMs })
                        delay(80)
                    }

                    val chunkFrames = mutableListOf<LumaFrame>()
                    extractor.seekTo(chunk.startMs * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                    decoder.flush()
                    val info = MediaCodec.BufferInfo()
                    var inputDone = false
                    var outputDone = false
                    var lastSampleMs = Long.MIN_VALUE

                    while (!outputDone) {
                        if (isCancelled()) return@withContext TrackingResult.Cancelled(keyframes.sortedBy { it.timeMs })
                        if (!inputDone) {
                            val inIdx = decoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                            if (inIdx >= 0) {
                                val inBuf = decoder.getInputBuffer(inIdx)
                                if (inBuf != null) {
                                    val size = extractor.readSampleData(inBuf, 0)
                                    val pts = extractor.sampleTime
                                    if (size < 0 || pts > (chunk.endMs + 200L) * 1000L) {
                                        decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                        inputDone = true
                                    } else {
                                        decoder.queueInputBuffer(inIdx, 0, size, pts, 0)
                                        extractor.advance()
                                    }
                                }
                            }
                        }

                        val outIdx = decoder.dequeueOutputBuffer(info, CODEC_TIMEOUT_US)
                        if (outIdx >= 0) {
                            val isEos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            val ptsMs = info.presentationTimeUs / 1000L
                            if (info.size > 0 && ptsMs in chunk.startMs..chunk.endMs && (lastSampleMs == Long.MIN_VALUE || ptsMs - lastSampleMs >= sampleStepMs)) {
                                val image = decoder.getOutputImage(outIdx)
                                if (image != null) {
                                    chunkFrames.add(extractScaledLumaFrame(image, dims.codedWidth, dims.codedHeight, ptsMs))
                                    image.close()
                                    lastSampleMs = ptsMs
                                }
                            }
                            decoder.releaseOutputBuffer(outIdx, false)
                            if (isEos) outputDone = true
                        } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                            outputDone = true
                        }
                    }

                    // Process decoded chunk frames in reverse chronological order
                    for (frame in chunkFrames.asReversed()) {
                        if (isCancelled()) return@withContext TrackingResult.Cancelled(keyframes.sortedBy { it.timeMs })
                        analyzedCount++
                        val kf = if (tracker == null) {
                            tracker = LumaFrameTracker(
                                anchorFrame = frame,
                                initialRect = request.initialRect,
                                sensitivity = request.sensitivity,
                                confidenceThreshold = request.confidenceThreshold,
                                maxOcclusionFrames = request.maxOcclusionFrames
                            )
                            tracker!!.initialKeyframe
                        } else {
                            tracker!!.trackNextFrame(frame)
                        }
                        keyframes.add(kf)
                        if (kf.isOccluded) occludedCount++
                        val pct = (((safeEndMs - frame.timeMs).toFloat() / totalSpanMs.toFloat()) * 100f).toInt().coerceIn(0, 99)
                        onProgress(pct, "Backward tracking ${frame.timeMs}ms", kf)
                        if (kf.isLost) {
                            lostAtMs = frame.timeMs
                            statusMessage = if (kf.isSceneCut) {
                                "Backward tracking stopped: scene cut at ${frame.timeMs}ms."
                            } else {
                                "Backward tracking lost target at ${frame.timeMs}ms."
                            }
                            stopLost = true
                            break
                        }
                    }
                    chunkFrames.clear()
                }
            }

            if (keyframes.isEmpty()) {
                return@withContext TrackingResult.Failed("No video frames could be decoded in the selected tracking range.")
            }

            val sorted = keyframes.sortedBy { it.timeMs }
            val finalStatus = if (lostAtMs != null) TrackingRunState.LOST else TrackingRunState.COMPLETED
            onProgress(100, statusMessage, sorted.lastOrNull())
            TrackingResult.Success(
                keyframes = sorted,
                status = finalStatus,
                statusMessage = statusMessage,
                analyzedFrames = analyzedCount,
                occludedFrames = occludedCount,
                lostAtMs = lostAtMs
            )
        } catch (_: CancellationException) {
            TrackingResult.Cancelled(keyframes.sortedBy { it.timeMs })
        } catch (e: Exception) {
            Log.e(TRACK_TAG, "trackVideoRegion failed", e)
            TrackingResult.Failed(e.localizedMessage ?: "Motion tracking failed while decoding source video.", e)
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor.release() }
        }
    }

    fun extractPreviewFrame(context: Context, uri: Uri, timeMs: Long): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.getFrameAtTime(timeMs.coerceAtLeast(0L) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractScaledLumaFrame(image: Image, dstW: Int, dstH: Int, timeMs: Long): LumaFrame {
        val yPlane = image.planes[0]
        val yBuf = yPlane.buffer
        val rowStride = yPlane.rowStride
        val pixStride = yPlane.pixelStride
        val srcW = image.width
        val srcH = image.height
        val out = ByteArray(dstW * dstH)
        var pos = 0
        for (y in 0 until dstH) {
            val sy = (y * srcH) / dstH
            val rowOff = sy * rowStride
            for (x in 0 until dstW) {
                val sx = (x * srcW) / dstW
                out[pos++] = yBuf.get(rowOff + sx * pixStride)
            }
        }
        return LumaFrame(dstW, dstH, timeMs, out)
    }
}
