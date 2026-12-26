package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Compact visual signature extracted from a real decoded video frame.
 */
data class SceneFrameSignature(
    val timeMs: Long,
    val rgbHistogram: FloatArray, // 3 * 16 = 48 normalized bins
    val lumaGrid: FloatArray,     // 16 * 12 = 192 normalized luminance cells
    val meanBrightness: Float
)

data class FrameVisualDiff(
    val histogramDiff: Float, // [0..1]
    val pixelDiff: Float,     // [0..1]
    val combinedScore: Float, // [0..1]
    val meanLumaDelta: Float  // [-1..1]
)

data class SceneDetectionOutput(
    val boundaries: List<DetectedSceneBoundary>,
    val framesAnalyzed: Int,
    val flashFramesRejected: Int
)

sealed class SceneAnalysisResult {
    data class Success(
        val output: SceneDetectionOutput,
        val videoDurationMs: Long,
        val warnings: List<String> = emptyList()
    ) : SceneAnalysisResult()

    data class Cancelled(val message: String = "Scene detection cancelled.") : SceneAnalysisResult()
    data class Failed(val message: String, val cause: Throwable? = null) : SceneAnalysisResult()
}

/**
 * Pure deterministic visual scene analyzer (100% JVM-testable with raw ARGB pixel arrays).
 */
object SceneFrameAnalyzer {

    const val HIST_BINS = 16
    const val GRID_W = 16
    const val GRID_H = 12

    fun computeSignature(
        argbPixels: IntArray,
        width: Int,
        height: Int,
        timeMs: Long
    ): SceneFrameSignature {
        val hist = FloatArray(HIST_BINS * 3)
        val grid = FloatArray(GRID_W * GRID_H)
        val gridCounts = IntArray(GRID_W * GRID_H)
        val total = min(argbPixels.size, width * height).coerceAtLeast(1)
        var lumaSum = 0.0

        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        // Subsample large frames evenly for fast bounded CPU work
        val stride = max(1, sqrt(total / 2500.0).toInt())

        var sampledCount = 0
        var y = 0
        while (y < safeH) {
            val gy = ((y.toLong() * GRID_H) / safeH).toInt().coerceIn(0, GRID_H - 1)
            val rowOff = y * safeW
            var x = 0
            while (x < safeW) {
                val idx = rowOff + x
                if (idx < argbPixels.size) {
                    val px = argbPixels[idx]
                    val r = (px ushr 16) and 0xFF
                    val g = (px ushr 8) and 0xFF
                    val b = px and 0xFF
                    val rb = (r * HIST_BINS) / 256
                    val gb = (g * HIST_BINS) / 256
                    val bb = (b * HIST_BINS) / 256
                    hist[rb] += 1f
                    hist[HIST_BINS + gb] += 1f
                    hist[HIST_BINS * 2 + bb] += 1f

                    val luma = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                    lumaSum += luma
                    val gx = ((x.toLong() * GRID_W) / safeW).toInt().coerceIn(0, GRID_W - 1)
                    val gIdx = gy * GRID_W + gx
                    grid[gIdx] += luma
                    gridCounts[gIdx]++
                    sampledCount++
                }
                x += stride
            }
            y += stride
        }

        val inv = if (sampledCount > 0) 1f / sampledCount else 0f
        for (i in hist.indices) hist[i] *= inv
        for (i in grid.indices) {
            if (gridCounts[i] > 0) grid[i] /= gridCounts[i].toFloat()
        }
        val meanBrightness = (lumaSum * inv).toFloat().coerceIn(0f, 1f)
        return SceneFrameSignature(
            timeMs = timeMs,
            rgbHistogram = hist,
            lumaGrid = grid,
            meanBrightness = meanBrightness
        )
    }

    fun compareSignatures(prev: SceneFrameSignature, curr: SceneFrameSignature): FrameVisualDiff {
        // L1 normalized distance divided by 2 per channel -> [0..1]
        var histDiffSum = 0f
        for (ch in 0 until 3) {
            val base = ch * HIST_BINS
            var chL1 = 0f
            for (b in 0 until HIST_BINS) {
                chL1 += abs(prev.rgbHistogram[base + b] - curr.rgbHistogram[base + b])
            }
            histDiffSum += (chL1 * 0.5f).coerceIn(0f, 1f)
        }
        val histDiff = (histDiffSum / 3f).coerceIn(0f, 1f)

        var pixSum = 0f
        val cells = min(prev.lumaGrid.size, curr.lumaGrid.size).coerceAtLeast(1)
        for (i in 0 until cells) {
            pixSum += abs(prev.lumaGrid[i] - curr.lumaGrid[i])
        }
        val pixelDiff = (pixSum / cells).coerceIn(0f, 1f)
        val combined = (histDiff * 0.62f + pixelDiff * 0.38f).coerceIn(0f, 1f)
        return FrameVisualDiff(
            histogramDiff = histDiff,
            pixelDiff = pixelDiff,
            combinedScore = combined,
            meanLumaDelta = (curr.meanBrightness - prev.meanBrightness).coerceIn(-1f, 1f)
        )
    }

    /**
     * Detects hard cuts AND gradual transitions while rejecting transient flash frames.
     */
    fun detectSceneBoundaries(
        signatures: List<SceneFrameSignature>,
        rawConfig: SceneDetectionConfig
    ): SceneDetectionOutput {
        if (!rawConfig.enabled || signatures.size < 2) {
            return SceneDetectionOutput(emptyList(), signatures.size, 0)
        }
        val config = rawConfig.normalized()
        val ordered = signatures.sortedBy { it.timeMs }

        // Map sensitivity [0..1] -> hard cut threshold [0.60..0.18]
        val hardThreshold = (0.60f - config.sensitivity * 0.42f).coerceIn(0.16f, 0.65f)
        val gradualThreshold = (hardThreshold * 1.15f).coerceIn(0.24f, 0.72f)
        val flashReturnMaxDiff = (hardThreshold * 0.65f).coerceIn(0.10f, 0.35f)

        val boundaries = mutableListOf<DetectedSceneBoundary>()
        var lastBoundaryMs = ordered.first().timeMs
        var flashRejected = 0

        // Anchor for gradual cross-dissolve / fade detection
        var anchorIdx = 0
        var anchorMs = ordered.first().timeMs

        var i = 1
        while (i < ordered.size) {
            val prev = ordered[i - 1]
            val curr = ordered[i]
            val diff = compareSignatures(prev, curr)

            if (diff.combinedScore >= hardThreshold) {
                // Flash-frame guard: check if frames right after this spike return close to `prev`.
                var isFlash = false
                if (config.flashFrameMaxMs > 0L) {
                    var look = i + 1
                    while (look < ordered.size && (ordered[look].timeMs - curr.timeMs) <= config.flashFrameMaxMs) {
                        val returnDiff = compareSignatures(prev, ordered[look])
                        val isBrightSpike = abs(diff.meanLumaDelta) >= 0.14f
                        if (returnDiff.combinedScore < flashReturnMaxDiff && (isBrightSpike || returnDiff.histogramDiff < diff.histogramDiff * 0.45f)) {
                            isFlash = true
                            flashRejected++
                            i = look // skip over the flash spike
                            break
                        }
                        look++
                    }
                }

                // If the frame after `curr` continues drifting noticeably (rather than settling on a new shot),
                // classify this as part of a gradual dissolve/fade instead of a single-frame hard cut.
                val nextDiff = if (!isFlash && config.detectGradualTransitions && i + 1 < ordered.size) {
                    compareSignatures(curr, ordered[i + 1])
                } else null
                val continuesDissolving = nextDiff != null && nextDiff.combinedScore >= hardThreshold * 0.55f

                if (!isFlash && !continuesDissolving && (curr.timeMs - lastBoundaryMs) >= config.minSceneDurationMs) {
                    val conf = ((diff.combinedScore / hardThreshold.coerceAtLeast(0.01f)) * 0.68f).coerceIn(0.45f, 0.99f)
                    boundaries.add(
                        DetectedSceneBoundary(
                            timeMs = curr.timeMs,
                            confidence = conf,
                            histogramDiff = diff.histogramDiff,
                            pixelDiff = diff.pixelDiff,
                            isGradualTransition = false,
                            transitionStartMs = prev.timeMs,
                            transitionEndMs = curr.timeMs
                        )
                    )
                    lastBoundaryMs = curr.timeMs
                    anchorIdx = i
                    anchorMs = curr.timeMs
                } else if (!isFlash && continuesDissolving && (curr.timeMs - anchorMs) >= 350L) {
                    val drift = compareSignatures(ordered[anchorIdx], curr)
                    if (drift.combinedScore >= gradualThreshold && (curr.timeMs - lastBoundaryMs) >= config.minSceneDurationMs) {
                        val midMs = (anchorMs + curr.timeMs) / 2L
                        val conf = ((drift.combinedScore / gradualThreshold.coerceAtLeast(0.01f)) * 0.60f).coerceIn(0.40f, 0.92f)
                        boundaries.add(
                            DetectedSceneBoundary(
                                timeMs = midMs,
                                confidence = conf,
                                histogramDiff = drift.histogramDiff,
                                pixelDiff = drift.pixelDiff,
                                isGradualTransition = true,
                                transitionStartMs = anchorMs,
                                transitionEndMs = curr.timeMs
                            )
                        )
                        lastBoundaryMs = midMs
                        anchorIdx = i
                        anchorMs = curr.timeMs
                    }
                }
            } else if (config.detectGradualTransitions) {
                // Detect gradual dissolves/fades over a rolling multi-frame span
                val spanMs = curr.timeMs - anchorMs
                if (spanMs >= 350L && (i - anchorIdx) >= 2) {
                    val drift = compareSignatures(ordered[anchorIdx], curr)
                    if (drift.combinedScore >= gradualThreshold && (curr.timeMs - lastBoundaryMs) >= config.minSceneDurationMs) {
                        val midMs = (anchorMs + curr.timeMs) / 2L
                        val conf = ((drift.combinedScore / gradualThreshold.coerceAtLeast(0.01f)) * 0.60f).coerceIn(0.40f, 0.92f)
                        boundaries.add(
                            DetectedSceneBoundary(
                                timeMs = midMs,
                                confidence = conf,
                                histogramDiff = drift.histogramDiff,
                                pixelDiff = drift.pixelDiff,
                                isGradualTransition = true,
                                transitionStartMs = anchorMs,
                                transitionEndMs = curr.timeMs
                            )
                        )
                        lastBoundaryMs = midMs
                        anchorIdx = i
                        anchorMs = curr.timeMs
                    } else if (spanMs > 1800L) {
                        // Slide anchor forward to avoid drifting over slow camera pans
                        anchorIdx = (i - 1).coerceAtLeast(0)
                        anchorMs = ordered[anchorIdx].timeMs
                    }
                }
            }
            i++
        }

        return SceneDetectionOutput(
            boundaries = boundaries.sortedBy { it.timeMs },
            framesAnalyzed = ordered.size,
            flashFramesRejected = flashRejected
        )
    }
}

/**
 * Extracts real downsampled frames via MediaMetadataRetriever and detects real scene boundaries.
 */
object RealSceneDetectionEngine {

    suspend fun detectScenes(
        context: Context,
        sourceUri: Uri,
        config: SceneDetectionConfig,
        startMs: Long = 0L,
        endMs: Long = -1L,
        isCancelled: () -> Boolean = { false },
        onProgress: (percent: Int, message: String) -> Unit = { _, _ -> }
    ): SceneAnalysisResult = withContext(Dispatchers.IO) {
        val safeConfig = config.normalized()
        val retriever = MediaMetadataRetriever()
        val signatures = mutableListOf<SceneFrameSignature>()
        val warnings = mutableListOf<String>()

        try {
            retriever.setDataSource(context, sourceUri)
            val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val totalDurMs = durStr?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            if (totalDurMs <= 0L) {
                return@withContext SceneAnalysisResult.Failed("Video has zero or unreadable duration.")
            }

            val rangeStart = startMs.coerceIn(0L, totalDurMs)
            val rangeEnd = if (endMs > rangeStart) min(endMs, totalDurMs) else totalDurMs
            val span = (rangeEnd - rangeStart).coerceAtLeast(1L)

            // Cap maximum sampled frames for long videos so memory/time stay bounded
            val maxSamples = 260
            val dynamicStepMs = max(safeConfig.sampleIntervalMs, (span / maxSamples).coerceAtLeast(safeConfig.sampleIntervalMs))
            if (dynamicStepMs > safeConfig.sampleIntervalMs) {
                warnings.add("Long clip sampled every ${dynamicStepMs}ms to keep analysis responsive.")
            }

            var tMs = rangeStart
            var pixelBuf = IntArray(0)
            var lastPct = -1

            while (tMs <= rangeEnd) {
                currentCoroutineContext().ensureActive()
                if (isCancelled()) {
                    return@withContext SceneAnalysisResult.Cancelled()
                }

                val bmp: Bitmap? = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        retriever.getScaledFrameAtTime(tMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST, 96, 96)
                    } else {
                        retriever.getFrameAtTime(tMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                    }
                } catch (_: Exception) {
                    null
                }

                if (bmp != null) {
                    try {
                        val w = bmp.width
                        val h = bmp.height
                        val needed = w * h
                        if (pixelBuf.size < needed) pixelBuf = IntArray(needed)
                        bmp.getPixels(pixelBuf, 0, w, 0, 0, w, h)
                        signatures.add(SceneFrameAnalyzer.computeSignature(pixelBuf, w, h, tMs))
                    } finally {
                        bmp.recycle()
                    }
                }

                val pct = (((tMs - rangeStart) * 100L) / span).toInt().coerceIn(0, 99)
                if (pct >= lastPct + 6) {
                    lastPct = pct
                    onProgress(pct, "Scanning video frames ($pct%)...")
                }

                if (tMs == rangeEnd) break
                tMs = min(rangeEnd, tMs + dynamicStepMs)
            }

            if (signatures.size < 2) {
                warnings.add("Fewer than 2 readable video frames were decoded for scene detection.")
            }

            val output = SceneFrameAnalyzer.detectSceneBoundaries(signatures, safeConfig)
            onProgress(100, "Scene scan complete (${output.boundaries.size} boundary(ies)).")

            SceneAnalysisResult.Success(
                output = output,
                videoDurationMs = totalDurMs,
                warnings = warnings
            )
        } catch (ce: CancellationException) {
            SceneAnalysisResult.Cancelled()
        } catch (e: Exception) {
            SceneAnalysisResult.Failed(
                message = "Scene detection failed: ${e.localizedMessage ?: e.javaClass.simpleName}",
                cause = e
            )
        } finally {
            runCatching { retriever.release() }
        }
    }
}
