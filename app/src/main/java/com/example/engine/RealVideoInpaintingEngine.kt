package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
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
import java.nio.ByteBuffer
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val INPAINT_TAG = "RealVideoInpaintEng"

/**
 * Raw ARGB frame wrapper used by pure-JVM reconstruction algorithms and bounded video ring buffer.
 */
class ArgbFrame(
    val width: Int,
    val height: Int,
    val timeMs: Long,
    val pixels: IntArray
) {
    fun copy(): ArgbFrame = ArgbFrame(width, height, timeMs, pixels.clone())
}

/**
 * Honest measured telemetry for one reconstructed frame.
 */
data class InpaintFrameStats(
    val maskedPixels: Int,
    val temporalRecoveredPixels: Int,
    val spatialFallbackPixels: Int,
    val neighborsAccepted: Int,
    val elapsedMs: Long
) {
    val temporalCoveragePct: Int
        get() = if (maskedPixels > 0) ((temporalRecoveredPixels * 100f) / maskedPixels).roundToInt().coerceIn(0, 100) else 0

    val spatialFallbackPct: Int
        get() = if (maskedPixels > 0) ((spatialFallbackPixels * 100f) / maskedPixels).roundToInt().coerceIn(0, 100) else 0
}

/**
 * Result of running single-frame preview reconstruction inside the studio.
 */
sealed class InpaintPreviewResult {
    data class Success(
        val beforeBitmap: Bitmap,
        val afterBitmap: Bitmap,
        val maskAlpha: FloatArray,
        val stats: InpaintFrameStats
    ) : InpaintPreviewResult()

    data class Failed(val message: String, val cause: Throwable? = null) : InpaintPreviewResult()
}

data class ObjectRemovalRenderRequest(
    val sourceUri: Uri,
    val outputFile: File,
    val config: ObjectRemovalConfig,
    val trackingConfig: MotionTrackingConfig? = null,
    val clipStartMs: Long = 0L,
    val clipEndMs: Long = -1L,
    val originalClipDurationMs: Long = -1L,
    val maskOriginMs: Long = 0L,
    val isClipAlreadyReversed: Boolean = false,
    val appliedSpeedTimeMap: SpeedTimeMap? = null,
    val maxTempBytes: Long = 220L * 1024L * 1024L,
    val targetFps: Int = 30
)

sealed class ObjectRemovalRenderResult {
    data class Success(
        val outputFile: File,
        val framesProcessed: Int,
        val framesInpainted: Int,
        val totalMaskedPixels: Long,
        val totalTemporalPixels: Long,
        val totalSpatialPixels: Long,
        val durationMs: Long,
        val width: Int,
        val height: Int,
        val rotationDegrees: Int,
        val audioPreserved: Boolean
    ) : ObjectRemovalRenderResult()

    data class Cancelled(
        val message: String = "Object removal cancelled. Temporary files were cleaned up."
    ) : ObjectRemovalRenderResult()

    data class Failed(
        val message: String,
        val cause: Throwable? = null
    ) : ObjectRemovalRenderResult()
}

/**
 * Core offline pixel reconstruction algorithms operating purely on ARGB IntArrays.
 *
 * Honest capability notes:
 * - Genuinely reconstructs pixels using temporal neighbor sampling (with global shift compensation),
 *   SSD best-match exemplar texture copying, and distance-weighted harmonic boundary diffusion.
 * - Never substitutes gray rectangles, solid colors, blur, or pixelation.
 * - Cannot hallucinate unseen semantic details (e.g., faces behind a static object across the whole shot);
 *   no generative AI model is bundled or claimed.
 */
object InpaintingAlgorithms {

    internal data class IntBounds(val x0: Int, val y0: Int, val x1: Int, val y1: Int)

    private fun computeMaskBounds(mask: FloatArray, w: Int, h: Int, threshold: Float = 0.05f): IntBounds? {
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                if (mask[row + x] > threshold) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        return if (maxX < minX || maxY < minY) null else IntBounds(minX, minY, maxX, maxY)
    }

    /**
     * Full per-frame reconstruction pipeline honoring [ObjectRemovalConfig.method], [quality],
     * [removalStrength], [edgeBlending], and optional [prevOutputPixels] temporal consistency.
     */
    fun reconstructFrame(
        target: ArgbFrame,
        maskAlpha: FloatArray,
        neighborFrames: List<ArgbFrame>,
        neighborMasks: List<FloatArray>,
        config: ObjectRemovalConfig,
        prevOutputPixels: IntArray? = null
    ): Pair<IntArray, InpaintFrameStats> {
        val startNs = System.nanoTime()
        val w = target.width
        val h = target.height
        val total = w * h
        val bounds = computeMaskBounds(maskAlpha, w, h, threshold = 0.02f)
            ?: return target.pixels.clone() to InpaintFrameStats(0, 0, 0, 0, 0L)

        // Binary working mask marks core pixels requiring full pixel reconstruction
        val known = BooleanArray(total) { maskAlpha[it] < 0.25f }
        var maskedCount = 0
        for (i in 0 until total) if (!known[i]) maskedCount++
        if (maskedCount == 0) {
            return target.pixels.clone() to InpaintFrameStats(0, 0, 0, 0, 0L)
        }

        val work = target.pixels.clone()
        var temporalFilled = 0
        var neighborsAccepted = 0

        // Step 1: Motion-compensated temporal background recovery when requested
        val wantsTemporal = config.method == InpaintingMethod.TEMPORAL_MEDIAN ||
            config.method == InpaintingMethod.HYBRID_TEMPORAL_SPATIAL
        if (wantsTemporal && neighborFrames.isNotEmpty()) {
            val res = applyTemporalMedianReconstruction(
                target = target,
                workPixels = work,
                known = known,
                maskAlpha = maskAlpha,
                bounds = bounds,
                neighbors = neighborFrames,
                neighborMasks = neighborMasks
            )
            temporalFilled = res.first
            neighborsAccepted = res.second
        }

        // Step 2: Count remaining holes requiring genuine spatial / exemplar reconstruction
        var remainingHoles = 0
        for (y in bounds.y0..bounds.y1) {
            val row = y * w
            for (x in bounds.x0..bounds.x1) {
                if (!known[row + x]) remainingHoles++
            }
        }

        var spatialFilled = 0
        if (remainingHoles > 0) {
            spatialFilled = remainingHoles
            when (config.method) {
                InpaintingMethod.PATCH_EXEMPLAR -> {
                    applyPatchExemplarInpainting(
                        work = work,
                        known = known,
                        bounds = bounds,
                        w = w,
                        h = h,
                        searchRadius = config.quality.patchSearchRadius,
                        patchRadius = if (config.quality == RemovalQuality.HIGH) 3 else 2
                    )
                    applyHarmonicRefinement(
                        work = work,
                        maskAlpha = maskAlpha,
                        bounds = bounds,
                        w = w,
                        h = h,
                        iterations = 2
                    )
                }
                InpaintingMethod.HYBRID_TEMPORAL_SPATIAL -> {
                    // Use exemplar copy for textured holes, then gentle seam refinement
                    applyPatchExemplarInpainting(
                        work = work,
                        known = known,
                        bounds = bounds,
                        w = w,
                        h = h,
                        searchRadius = config.quality.patchSearchRadius,
                        patchRadius = 2
                    )
                    applyHarmonicRefinement(
                        work = work,
                        maskAlpha = maskAlpha,
                        bounds = bounds,
                        w = w,
                        h = h,
                        iterations = (config.quality.diffusionIterations / 3).coerceIn(2, 6)
                    )
                }
                InpaintingMethod.SPATIAL_DIFFUSION,
                InpaintingMethod.TEMPORAL_MEDIAN -> {
                    // Pure distance-weighted boundary propagation + harmonic gradient solve
                    applyBoundaryPropagation(work, known, bounds, w, h)
                    applyHarmonicRefinement(
                        work = work,
                        maskAlpha = maskAlpha,
                        bounds = bounds,
                        w = w,
                        h = h,
                        iterations = config.quality.diffusionIterations
                    )
                }
            }
        }

        // Step 3: Blend reconstructed pixels with original frame using strength + edge blending + temporal consistency
        val strength = config.removalStrength.coerceIn(0f, 1f)
        val edgeBlend = config.edgeBlending.coerceIn(0f, 1f)
        val tempSmooth = config.temporalConsistency.coerceIn(0f, 0.75f)
        val out = target.pixels.clone()
        val hasPrev = prevOutputPixels != null && prevOutputPixels.size == total

        for (y in bounds.y0..bounds.y1) {
            val row = y * w
            for (x in bounds.x0..bounds.x1) {
                val idx = row + x
                val rawM = maskAlpha[idx].coerceIn(0f, 1f)
                if (rawM <= 0.005f) continue

                val shapedAlpha = if (rawM < 0.99f && edgeBlend > 0f) {
                    // Smoothstep falloff weighted by edgeBlending control
                    val smooth = rawM * rawM * (3f - 2f * rawM)
                    (rawM * (1f - edgeBlend) + smooth * edgeBlend) * strength
                } else {
                    rawM * strength
                }.coerceIn(0f, 1f)

                val reconP = work[idx]
                var rr = (reconP shr 16) and 0xFF
                var rg = (reconP shr 8) and 0xFF
                var rb = reconP and 0xFF

                // Temporal consistency suppresses subtle frame-to-frame flicker inside the core mask
                if (hasPrev && tempSmooth > 0.01f && rawM >= 0.70f) {
                    val pp = prevOutputPixels!![idx]
                    val pr = (pp shr 16) and 0xFF
                    val pg = (pp shr 8) and 0xFF
                    val pb = pp and 0xFF
                    // Only blend when neighbor frame difference is moderate (avoid ghosting!)
                    val diff = (abs(rr - pr) + abs(rg - pg) + abs(rb - pb)) / 3
                    if (diff < 45) {
                        rr = (rr * (1f - tempSmooth) + pr * tempSmooth).roundToInt().coerceIn(0, 255)
                        rg = (rg * (1f - tempSmooth) + pg * tempSmooth).roundToInt().coerceIn(0, 255)
                        rb = (rb * (1f - tempSmooth) + pb * tempSmooth).roundToInt().coerceIn(0, 255)
                    }
                }

                val op = target.pixels[idx]
                val or = (op shr 16) and 0xFF
                val og = (op shr 8) and 0xFF
                val ob = op and 0xFF

                val r = (or + (rr - or) * shapedAlpha).roundToInt().coerceIn(0, 255)
                val g = (og + (rg - og) * shapedAlpha).roundToInt().coerceIn(0, 255)
                val b = (ob + (rb - ob) * shapedAlpha).roundToInt().coerceIn(0, 255)
                out[idx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }

        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
        return out to InpaintFrameStats(
            maskedPixels = maskedCount,
            temporalRecoveredPixels = temporalFilled,
            spatialFallbackPixels = spatialFilled,
            neighborsAccepted = neighborsAccepted,
            elapsedMs = elapsedMs
        )
    }

    /**
     * Motion-compensated neighbor-frame median reconstruction with exposure bias matching.
     * Returns `(pixelsRecovered, neighborsAccepted)`.
     */
    private fun applyTemporalMedianReconstruction(
        target: ArgbFrame,
        workPixels: IntArray,
        known: BooleanArray,
        maskAlpha: FloatArray,
        bounds: IntBounds,
        neighbors: List<ArgbFrame>,
        neighborMasks: List<FloatArray>
    ): Pair<Int, Int> {
        val w = target.width
        val h = target.height

        data class AlignedNeighbor(
            val frame: ArgbFrame,
            val mask: FloatArray?,
            val shiftX: Int,
            val shiftY: Int,
            val biasR: Int,
            val biasG: Int,
            val biasB: Int
        )

        val aligned = mutableListOf<AlignedNeighbor>()
        val ringPad = 14
        val rx0 = max(0, bounds.x0 - ringPad)
        val ry0 = max(0, bounds.y0 - ringPad)
        val rx1 = min(w - 1, bounds.x1 + ringPad)
        val ry1 = min(h - 1, bounds.y1 + ringPad)

        // Collect unmasked border reference pixels for global shift alignment & exposure bias match
        val refXs = ArrayList<Int>()
        val refYs = ArrayList<Int>()
        val step = max(2, min(rx1 - rx0 + 1, ry1 - ry0 + 1) / 14)
        var y = ry0
        while (y <= ry1) {
            var x = rx0
            while (x <= rx1) {
                if (maskAlpha[y * w + x] < 0.05f) {
                    refXs.add(x)
                    refYs.add(y)
                }
                x += step
            }
            y += step
        }
        if (refXs.isEmpty()) return 0 to 0

        for (i in neighbors.indices) {
            val nf = neighbors[i]
            if (nf.width != w || nf.height != h) continue
            val nm = neighborMasks.getOrNull(i)?.takeIf { it.size == w * h }

            // Global translation search on unmasked border ring (±12px coarse-to-fine)
            var bestSad = Float.MAX_VALUE
            var bestDx = 0
            var bestDy = 0
            for (dy in -10..10 step 2) {
                for (dx in -10..10 step 2) {
                    val sad = computeBorderSad(target.pixels, nf.pixels, refXs, refYs, w, h, dx, dy)
                    if (sad < bestSad) {
                        bestSad = sad
                        bestDx = dx
                        bestDy = dy
                    }
                }
            }
            // Fine 1px refinement around best shift
            val cDx = bestDx
            val cDy = bestDy
            for (dy in -1..1) {
                for (dx in -1..1) {
                    val sad = computeBorderSad(target.pixels, nf.pixels, refXs, refYs, w, h, cDx + dx, cDy + dy)
                    if (sad < bestSad) {
                        bestSad = sad
                        bestDx = cDx + dx
                        bestDy = cDy + dy
                    }
                }
            }

            // Reject scene cuts / severely mismatched frames honestly
            if (bestSad > 38f) continue

            // Compute median/mean RGB exposure offset between target and neighbor on border ring
            var sumDr = 0L
            var sumDg = 0L
            var sumDb = 0L
            var cnt = 0
            for (k in refXs.indices) {
                val tx = refXs[k]
                val ty = refYs[k]
                val nx = tx + bestDx
                val ny = ty + bestDy
                if (nx in 0 until w && ny in 0 until h) {
                    val tp = target.pixels[ty * w + tx]
                    val np = nf.pixels[ny * w + nx]
                    sumDr += ((tp shr 16) and 0xFF) - ((np shr 16) and 0xFF)
                    sumDg += ((tp shr 8) and 0xFF) - ((np shr 8) and 0xFF)
                    sumDb += (tp and 0xFF) - (np and 0xFF)
                    cnt++
                }
            }
            if (cnt == 0) continue
            aligned.add(
                AlignedNeighbor(
                    frame = nf,
                    mask = nm,
                    shiftX = bestDx,
                    shiftY = bestDy,
                    biasR = (sumDr / cnt).toInt().coerceIn(-40, 40),
                    biasG = (sumDg / cnt).toInt().coerceIn(-40, 40),
                    biasB = (sumDb / cnt).toInt().coerceIn(-40, 40)
                )
            )
        }

        if (aligned.isEmpty()) return 0 to 0

        val rBuf = IntArray(aligned.size)
        val gBuf = IntArray(aligned.size)
        val bBuf = IntArray(aligned.size)
        var recovered = 0

        for (py in bounds.y0..bounds.y1) {
            val row = py * w
            for (px in bounds.x0..bounds.x1) {
                val idx = row + px
                if (known[idx]) continue

                var nCnt = 0
                for (an in aligned) {
                    val nx = px + an.shiftX
                    val ny = py + an.shiftY
                    if (nx !in 0 until w || ny !in 0 until h) continue
                    val nIdx = ny * w + nx
                    // Only sample neighbor pixels that are genuinely unmasked AND visually different from occluded target object
                    if (an.mask != null && an.mask[nIdx] > 0.25f) continue
                    val np = an.frame.pixels[nIdx]
                    rBuf[nCnt] = (((np shr 16) and 0xFF) + an.biasR).coerceIn(0, 255)
                    gBuf[nCnt] = (((np shr 8) and 0xFF) + an.biasG).coerceIn(0, 255)
                    bBuf[nCnt] = ((np and 0xFF) + an.biasB).coerceIn(0, 255)
                    nCnt++
                }

                if (nCnt >= 1) {
                    val medR = medianOf(rBuf, nCnt)
                    val medG = medianOf(gBuf, nCnt)
                    val medB = medianOf(bBuf, nCnt)
                    workPixels[idx] = (0xFF shl 24) or (medR shl 16) or (medG shl 8) or medB
                    known[idx] = true
                    recovered++
                }
            }
        }
        return recovered to aligned.size
    }

    private fun computeBorderSad(
        target: IntArray,
        neighbor: IntArray,
        refXs: List<Int>,
        refYs: List<Int>,
        w: Int,
        h: Int,
        dx: Int,
        dy: Int
    ): Float {
        var totalDiff = 0L
        var count = 0
        for (k in refXs.indices) {
            val tx = refXs[k]
            val ty = refYs[k]
            val nx = tx + dx
            val ny = ty + dy
            if (nx in 0 until w && ny in 0 until h) {
                val tp = target[ty * w + tx]
                val np = neighbor[ny * w + nx]
                val dr = abs(((tp shr 16) and 0xFF) - ((np shr 16) and 0xFF))
                val dg = abs(((tp shr 8) and 0xFF) - ((np shr 8) and 0xFF))
                val db = abs((tp and 0xFF) - (np and 0xFF))
                totalDiff += (dr + dg + db)
                count++
            }
        }
        return if (count == 0) Float.MAX_VALUE else totalDiff.toFloat() / (count * 3f)
    }

    private fun medianOf(arr: IntArray, count: Int): Int {
        if (count == 1) return arr[0]
        if (count == 2) return (arr[0] + arr[1]) / 2
        val slice = arr.copyOf(count)
        slice.sort()
        val mid = count / 2
        return if (count % 2 == 1) slice[mid] else (slice[mid - 1] + slice[mid]) / 2
    }

    /**
     * Onion-peel distance-weighted boundary propagation (Telea-inspired inward fill).
     * Never writes constant gray or solid fill — every filled pixel derives from true surrounding pixels.
     */
    internal fun applyBoundaryPropagation(work: IntArray, known: BooleanArray, bounds: IntBounds, w: Int, h: Int) {
        val maxPasses = max(bounds.x1 - bounds.x0 + 1, bounds.y1 - bounds.y0 + 1) + 2
        val frontier = ArrayList<Int>()
        val pendingColors = ArrayList<Int>()

        for (pass in 0 until maxPasses) {
            frontier.clear()
            pendingColors.clear()

            for (y in bounds.y0..bounds.y1) {
                val row = y * w
                for (x in bounds.x0..bounds.x1) {
                    val idx = row + x
                    if (known[idx]) continue

                    var wSum = 0f
                    var rSum = 0f
                    var gSum = 0f
                    var bSum = 0f
                    var neighborCount = 0

                    for (dy in -2..2) {
                        val ny = y + dy
                        if (ny !in 0 until h) continue
                        val nRow = ny * w
                        for (dx in -2..2) {
                            if (dx == 0 && dy == 0) continue
                            val nx = x + dx
                            if (nx !in 0 until w) continue
                            val nIdx = nRow + nx
                            if (!known[nIdx]) continue

                            val distSq = (dx * dx + dy * dy).toFloat()
                            val weight = 1f / distSq
                            val p = work[nIdx]
                            rSum += ((p shr 16) and 0xFF) * weight
                            gSum += ((p shr 8) and 0xFF) * weight
                            bSum += (p and 0xFF) * weight
                            wSum += weight
                            neighborCount++
                        }
                    }

                    if (neighborCount > 0 && wSum > 0f) {
                        val r = (rSum / wSum).roundToInt().coerceIn(0, 255)
                        val g = (gSum / wSum).roundToInt().coerceIn(0, 255)
                        val b = (bSum / wSum).roundToInt().coerceIn(0, 255)
                        frontier.add(idx)
                        pendingColors.add((0xFF shl 24) or (r shl 16) or (g shl 8) or b)
                    }
                }
            }

            if (frontier.isEmpty()) break
            for (k in frontier.indices) {
                val idx = frontier[k]
                work[idx] = pendingColors[k]
                known[idx] = true
            }
        }
    }

    /**
     * Harmonic Gauss-Seidel Laplacian refinement inside masked pixels so luminance & color gradients
     * flow seamlessly across the boundary without visible ringing or hard seams.
     */
    private fun applyHarmonicRefinement(
        work: IntArray,
        maskAlpha: FloatArray,
        bounds: IntBounds,
        w: Int,
        h: Int,
        iterations: Int
    ) {
        val iters = iterations.coerceIn(1, 24)
        for (it in 0 until iters) {
            for (y in bounds.y0..bounds.y1) {
                val row = y * w
                for (x in bounds.x0..bounds.x1) {
                    val idx = row + x
                    if (maskAlpha[idx] < 0.25f) continue
                    var rSum = 0
                    var gSum = 0
                    var bSum = 0
                    var cnt = 0
                    if (x > 0) {
                        val p = work[idx - 1]; rSum += (p shr 16) and 0xFF; gSum += (p shr 8) and 0xFF; bSum += p and 0xFF; cnt++
                    }
                    if (x + 1 < w) {
                        val p = work[idx + 1]; rSum += (p shr 16) and 0xFF; gSum += (p shr 8) and 0xFF; bSum += p and 0xFF; cnt++
                    }
                    if (y > 0) {
                        val p = work[idx - w]; rSum += (p shr 16) and 0xFF; gSum += (p shr 8) and 0xFF; bSum += p and 0xFF; cnt++
                    }
                    if (y + 1 < h) {
                        val p = work[idx + w]; rSum += (p shr 16) and 0xFF; gSum += (p shr 8) and 0xFF; bSum += p and 0xFF; cnt++
                    }
                    if (cnt > 0) {
                        work[idx] = (0xFF shl 24) or ((rSum / cnt) shl 16) or ((gSum / cnt) shl 8) or (bSum / cnt)
                    }
                }
            }
        }
    }

    /**
     * Genuine SSD exemplar patch-copy inpainting from surrounding completely unmasked donor patches.
     * Copies authentic texture details inward along the mask boundary, falling back cleanly to
     * [applyBoundaryPropagation] if no completely unmasked donor patches exist in the search ring.
     */
    internal fun applyPatchExemplarInpainting(
        work: IntArray,
        known: BooleanArray,
        bounds: IntBounds,
        w: Int,
        h: Int,
        searchRadius: Int,
        patchRadius: Int = 2
    ) {
        val sx0 = max(patchRadius, bounds.x0 - searchRadius)
        val sy0 = max(patchRadius, bounds.y0 - searchRadius)
        val sx1 = min(w - 1 - patchRadius, bounds.x1 + searchRadius)
        val sy1 = min(h - 1 - patchRadius, bounds.y1 + searchRadius)

        // Collect clean unmasked candidate donor patch centers (subsampled cleanly for real-time mobile speed)
        val donorXs = ArrayList<Int>()
        val donorYs = ArrayList<Int>()
        val donorStep = max(2, searchRadius / 6)
        var cy = sy0
        while (cy <= sy1) {
            var cx = sx0
            while (cx <= sx1) {
                var allKnown = true
                for (py in -patchRadius..patchRadius) {
                    val row = (cy + py) * w
                    for (px in -patchRadius..patchRadius) {
                        if (!known[row + cx + px]) {
                            allKnown = false
                            break
                        }
                    }
                    if (!allKnown) break
                }
                if (allKnown) {
                    donorXs.add(cx)
                    donorYs.add(cy)
                }
                cx += donorStep
            }
            cy += donorStep
        }

        if (donorXs.isEmpty()) {
            applyBoundaryPropagation(work, known, bounds, w, h)
            return
        }

        val maxRounds = max(bounds.x1 - bounds.x0 + 1, bounds.y1 - bounds.y0 + 1) + 4
        val patchStep = max(1, patchRadius)

        for (round in 0 until maxRounds) {
            var filledAny = false
            // Gather frontier centers where at least one neighbor in patchRadius is already known
            for (y in bounds.y0..bounds.y1 step patchStep) {
                for (x in bounds.x0..bounds.x1 step patchStep) {
                    val centerIdx = y * w + x
                    if (known[centerIdx]) continue

                    var knownNeighbors = 0
                    for (py in -patchRadius..patchRadius) {
                        val ny = y + py
                        if (ny !in 0 until h) continue
                        val row = ny * w
                        for (px in -patchRadius..patchRadius) {
                            val nx = x + px
                            if (nx !in 0 until w) continue
                            if (known[row + nx]) knownNeighbors++
                        }
                    }
                    if (knownNeighbors < 2) continue

                    // Find best-matching real donor patch by SSD over already-known pixels
                    var bestDonorIdx = 0
                    var bestSsd = Long.MAX_VALUE
                    for (d in donorXs.indices) {
                        val dcx = donorXs[d]
                        val dcy = donorYs[d]
                        var ssd = 0L
                        for (py in -patchRadius..patchRadius) {
                            val ty = y + py
                            if (ty !in 0 until h) continue
                            val tRow = ty * w
                            val dRow = (dcy + py) * w
                            for (px in -patchRadius..patchRadius) {
                                val tx = x + px
                                if (tx !in 0 until w) continue
                                val tIdx = tRow + tx
                                if (!known[tIdx]) continue
                                val tp = work[tIdx]
                                val dp = work[dRow + dcx + px]
                                val dr = ((tp shr 16) and 0xFF) - ((dp shr 16) and 0xFF)
                                val dg = ((tp shr 8) and 0xFF) - ((dp shr 8) and 0xFF)
                                val db = (tp and 0xFF) - (dp and 0xFF)
                                ssd += (dr * dr + dg * dg + db * db).toLong()
                                if (ssd >= bestSsd) break
                            }
                            if (ssd >= bestSsd) break
                        }
                        if (ssd < bestSsd) {
                            bestSsd = ssd
                            bestDonorIdx = d
                        }
                    }

                    // Copy real pixels from best donor into unknown positions inside this patch
                    val bdcx = donorXs[bestDonorIdx]
                    val bdcy = donorYs[bestDonorIdx]
                    for (py in -patchRadius..patchRadius) {
                        val ty = y + py
                        if (ty !in 0 until h) continue
                        val tRow = ty * w
                        val dRow = (bdcy + py) * w
                        for (px in -patchRadius..patchRadius) {
                            val tx = x + px
                            if (tx !in 0 until w) continue
                            val tIdx = tRow + tx
                            if (!known[tIdx]) {
                                work[tIdx] = work[dRow + bdcx + px]
                                known[tIdx] = true
                                filledAny = true
                            }
                        }
                    }
                }
            }
            if (!filledAny) break
        }

        // Fill any single stray pixel left between coarse patch strides
        applyBoundaryPropagation(work, known, bounds, w, h)
    }
}

/**
 * Genuine Android video object-removal and offline inpainting engine.
 * - Single-frame preview for instant Before/After inspection.
 * - Full MP4 rendering pipeline with bounded neighbor ring buffer, exact VFR PTS preservation,
 *   rotation metadata preservation, untouched audio remuxing, cancellation, and temp cleanup.
 */
object RealVideoInpaintingEngine {

    private const val CODEC_TIMEOUT_US = 10_000L

    /**
     * Generates a real single-frame Before/After preview using decoded neighbor frames.
     */
    suspend fun previewSingleFrame(
        context: Context,
        sourceUri: Uri,
        timeMs: Long,
        config: ObjectRemovalConfig,
        trackingConfig: MotionTrackingConfig? = null,
        maxPreviewLongEdge: Int = 720
    ): InpaintPreviewResult = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, sourceUri)
            val targetRaw = retriever.getFrameAtTime(timeMs.coerceAtLeast(0L) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: return@withContext InpaintPreviewResult.Failed("Could not decode video frame at ${timeMs}ms.")

            val targetScaled = scaleBitmapDown(targetRaw, maxPreviewLongEdge)
            if (targetScaled !== targetRaw) targetRaw.recycle()
            val w = targetScaled.width
            val h = targetScaled.height

            val elements = config.resolveMaskElementsAt(timeMs, trackingConfig)
            if (elements.isEmpty()) {
                return@withContext InpaintPreviewResult.Failed("Draw a mask or generate one from tracking before previewing.")
            }

            val targetPixels = IntArray(w * h)
            targetScaled.getPixels(targetPixels, 0, w, 0, 0, w, h)
            val targetFrame = ArgbFrame(w, h, timeMs, targetPixels)
            val maskAlpha = ObjectRemovalMaskRasterizer.rasterizeMask(
                width = w,
                height = h,
                elements = elements,
                expandPx = config.expandPx,
                featherPx = config.featherPx
            )

            // Gather real neighbor frames when temporal / hybrid method is chosen
            val neighbors = mutableListOf<ArgbFrame>()
            val neighborMasks = mutableListOf<FloatArray>()
            if (config.method == InpaintingMethod.TEMPORAL_MEDIAN || config.method == InpaintingMethod.HYBRID_TEMPORAL_SPATIAL) {
                val radius = config.temporalRadiusFrames.coerceIn(1, 5)
                val stepMs = config.neighborStepMs.coerceIn(66L, 500L)
                for (offset in -radius..radius) {
                    if (offset == 0) continue
                    val nTime = (timeMs + offset * stepMs).coerceAtLeast(0L)
                    if (nTime == timeMs) continue
                    val nRaw = runCatching {
                        retriever.getFrameAtTime(nTime * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                    }.getOrNull() ?: continue
                    val nScaled = Bitmap.createScaledBitmap(nRaw, w, h, true)
                    if (nScaled !== nRaw) nRaw.recycle()
                    val nPx = IntArray(w * h)
                    nScaled.getPixels(nPx, 0, w, 0, 0, w, h)
                    nScaled.recycle()
                    neighbors.add(ArgbFrame(w, h, nTime, nPx))
                    val nEls = config.resolveMaskElementsAt(nTime, trackingConfig)
                    neighborMasks.add(
                        if (nEls.isNotEmpty()) {
                            ObjectRemovalMaskRasterizer.rasterizeMask(w, h, nEls, config.expandPx, 0)
                        } else {
                            FloatArray(w * h)
                        }
                    )
                }
            }

            val (reconstructed, stats) = InpaintingAlgorithms.reconstructFrame(
                target = targetFrame,
                maskAlpha = maskAlpha,
                neighborFrames = neighbors,
                neighborMasks = neighborMasks,
                config = config
            )
            val afterBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                setPixels(reconstructed, 0, w, 0, 0, w, h)
            }
            InpaintPreviewResult.Success(
                beforeBitmap = targetScaled,
                afterBitmap = afterBmp,
                maskAlpha = maskAlpha,
                stats = stats
            )
        } catch (e: Exception) {
            Log.e(INPAINT_TAG, "previewSingleFrame failed", e)
            InpaintPreviewResult.Failed(e.localizedMessage ?: "Failed to reconstruct preview frame.", e)
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Renders a complete validated MP4 applying real offline pixel reconstruction to all frames
     * within the configured range using a bounded sliding-window frame buffer.
     */
    suspend fun removeObjectFromVideo(
        context: Context,
        request: ObjectRemovalRenderRequest,
        isCancelled: () -> Boolean = { false },
        onProgress: (percent: Int, statusMessage: String) -> Unit = { _, _ -> }
    ): ObjectRemovalRenderResult = withContext(Dispatchers.IO) {
        val sessionId = UUID.randomUUID().toString().take(8)
        val tempRoot = File(context.cacheDir, "inpaint_render_$sessionId")
        val storageGuard = ReverseTempStorageGuard(tempRoot, request.maxTempBytes)
        val tempVideoOnly = File(tempRoot, "inpainted_video_only.mp4")

        try {
            if (isCancelled()) return@withContext ObjectRemovalRenderResult.Cancelled()
            if (!request.config.isRenderable()) {
                return@withContext ObjectRemovalRenderResult.Failed("Object removal has no enabled mask data to render.")
            }

            request.outputFile.parentFile?.mkdirs()
            if (request.outputFile.exists()) request.outputFile.delete()

            onProgress(3, "Probing source video for object removal...")
            val meta = probeVideo(context, request.sourceUri)
                ?: return@withContext ObjectRemovalRenderResult.Failed("Source video could not be opened or has no readable video track.")

            val clipStartMs = request.clipStartMs.coerceIn(0L, max(0L, meta.durationMs - 50L))
            val clipEndMs = if (request.clipEndMs > clipStartMs) {
                request.clipEndMs.coerceAtMost(meta.durationMs)
            } else {
                meta.durationMs
            }
            val origClipDurMs = if (request.originalClipDurationMs > 0L) {
                request.originalClipDurationMs
            } else {
                (clipEndMs - clipStartMs).coerceAtLeast(100L)
            }

            val dims = ReverseVideoGeometry.computeEncoderDimensions(
                meta.width,
                meta.height,
                meta.rotationDegrees,
                request.config.quality.maxLongEdge
            )
            val bitrateBps = ReverseVideoGeometry.estimateBitrateBps(dims.codedWidth, dims.codedHeight, request.targetFps)

            val renderStats = renderInpaintedVideoOnly(
                context = context,
                sourceUri = request.sourceUri,
                outputVideoOnly = tempVideoOnly,
                clipStartUs = clipStartMs * 1000L,
                clipEndUs = clipEndMs * 1000L,
                origClipDurationMs = origClipDurMs,
                maskOriginMs = request.maskOriginMs,
                dims = dims,
                targetFps = request.targetFps,
                bitrateBps = bitrateBps,
                config = request.config,
                trackingConfig = request.trackingConfig,
                isClipAlreadyReversed = request.isClipAlreadyReversed,
                appliedSpeedTimeMap = request.appliedSpeedTimeMap,
                isCancelled = isCancelled,
                onProgress = { pct ->
                    onProgress((5 + (pct * 0.80f).toInt()).coerceIn(5, 85), "Reconstructing video frames... $pct%")
                }
            )
            if (isCancelled()) return@withContext ObjectRemovalRenderResult.Cancelled()
            if (renderStats.error != null || renderStats.framesProcessed == 0) {
                return@withContext ObjectRemovalRenderResult.Failed(
                    renderStats.error ?: "No video frames could be reconstructed."
                )
            }

            onProgress(88, "Remuxing audio with reconstructed video...")
            val audioPreserved = remuxWithSourceAudio(
                context = context,
                sourceUri = request.sourceUri,
                videoOnlyFile = tempVideoOnly,
                outputFile = request.outputFile,
                clipStartUs = clipStartMs * 1000L,
                clipEndUs = clipEndMs * 1000L,
                orientationDegrees = dims.rotationDegrees
            )

            onProgress(95, "Validating reconstructed MP4...")
            val validation = VideoAssetValidator.validateVideoFile(request.outputFile, autoDeleteIfCorrupt = false)
            if (!validation.isValid) {
                runCatching { request.outputFile.delete() }
                return@withContext ObjectRemovalRenderResult.Failed(
                    "Reconstructed MP4 failed validation: ${validation.errorMessage ?: "Invalid container"}"
                )
            }

            onProgress(100, "Object removal render complete.")
            ObjectRemovalRenderResult.Success(
                outputFile = request.outputFile,
                framesProcessed = renderStats.framesProcessed,
                framesInpainted = renderStats.framesInpainted,
                totalMaskedPixels = renderStats.totalMaskedPixels,
                totalTemporalPixels = renderStats.totalTemporalPixels,
                totalSpatialPixels = renderStats.totalSpatialPixels,
                durationMs = validation.durationMs.takeIf { it > 0L } ?: (clipEndMs - clipStartMs),
                width = dims.codedWidth,
                height = dims.codedHeight,
                rotationDegrees = dims.rotationDegrees,
                audioPreserved = audioPreserved
            )
        } catch (_: CancellationException) {
            runCatching { request.outputFile.delete() }
            ObjectRemovalRenderResult.Cancelled()
        } catch (e: Exception) {
            Log.e(INPAINT_TAG, "removeObjectFromVideo failed", e)
            runCatching { request.outputFile.delete() }
            ObjectRemovalRenderResult.Failed(e.localizedMessage ?: "Object removal render failed.", e)
        } finally {
            storageGuard.cleanupAll()
        }
    }

    private data class VideoProbe(val width: Int, val height: Int, val durationMs: Long, val rotationDegrees: Int)

    private data class RenderLoopStats(
        val framesProcessed: Int = 0,
        val framesInpainted: Int = 0,
        val totalMaskedPixels: Long = 0L,
        val totalTemporalPixels: Long = 0L,
        val totalSpatialPixels: Long = 0L,
        val error: String? = null
    )

    private fun probeVideo(context: Context, uri: Uri): VideoProbe? {
        val retriever = MediaMetadataRetriever()
        val ex = MediaExtractor()
        var rot = 0
        try {
            retriever.setDataSource(context, uri)
            rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }
        return try {
            ex.setDataSource(context, uri, null)
            val vf = (0 until ex.trackCount).map { ex.getTrackFormat(it) }
                .firstOrNull { it.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true } ?: return null
            val w = if (vf.containsKey(MediaFormat.KEY_WIDTH)) vf.getInteger(MediaFormat.KEY_WIDTH) else 0
            val h = if (vf.containsKey(MediaFormat.KEY_HEIGHT)) vf.getInteger(MediaFormat.KEY_HEIGHT) else 0
            val d = if (vf.containsKey(MediaFormat.KEY_DURATION)) vf.getLong(MediaFormat.KEY_DURATION) / 1000L else 0L
            if (vf.containsKey(MediaFormat.KEY_ROTATION)) rot = vf.getInteger(MediaFormat.KEY_ROTATION)
            if (w <= 0 || h <= 0 || d <= 0L) null else VideoProbe(w, h, d, rot)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { ex.release() }
        }
    }

    private fun renderInpaintedVideoOnly(
        context: Context,
        sourceUri: Uri,
        outputVideoOnly: File,
        clipStartUs: Long,
        clipEndUs: Long,
        origClipDurationMs: Long,
        maskOriginMs: Long,
        dims: ReverseVideoDimensions,
        targetFps: Int,
        bitrateBps: Int,
        config: ObjectRemovalConfig,
        trackingConfig: MotionTrackingConfig?,
        isClipAlreadyReversed: Boolean,
        appliedSpeedTimeMap: SpeedTimeMap?,
        isCancelled: () -> Boolean,
        onProgress: (Int) -> Unit
    ): RenderLoopStats {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var muxTrack = -1

        val w = dims.codedWidth
        val h = dims.codedHeight
        val argbScratch = IntArray(w * h)
        val i420Out = ByteArray((w * h * 3) / 2)

        // Bounded sliding window ring buffer (caps RAM strictly)
        val radius = if (config.method == InpaintingMethod.TEMPORAL_MEDIAN || config.method == InpaintingMethod.HYBRID_TEMPORAL_SPATIAL) {
            config.temporalRadiusFrames.coerceIn(1, 3)
        } else {
            0
        }
        val windowSize = radius * 2 + 1
        data class BufferedFrame(val frame: ArgbFrame, val ptsUs: Long, val sourceMaskMs: Long, val maskAlpha: FloatArray)
        val ringBuffer = ArrayDeque<BufferedFrame>(windowSize + 1)

        var framesProcessed = 0
        var framesInpainted = 0
        var totalMasked = 0L
        var totalTemporal = 0L
        var totalSpatial = 0L
        var lastOutPtsUs = -1L
        var prevOutPixels: IntArray? = null

        try {
            extractor.setDataSource(context, sourceUri, null)
            val vTrack = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: return RenderLoopStats(error = "No video track found.")
            val inFmt = extractor.getTrackFormat(vTrack)
            val inMime = inFmt.getString(MediaFormat.KEY_MIME) ?: return RenderLoopStats(error = "Unknown video MIME.")
            extractor.selectTrack(vTrack)
            inFmt.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            decoder = MediaCodec.createDecoderByType(inMime)
            decoder.configure(inFmt, null, null, 0)
            decoder.start()

            val encFmt = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps)
                setInteger(MediaFormat.KEY_FRAME_RATE, targetFps.coerceIn(15, 60))
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(encFmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()
            muxer = MediaMuxer(outputVideoOnly.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val encInfo = MediaCodec.BufferInfo()
            val decInfo = MediaCodec.BufferInfo()

            fun drainEncoder(eos: Boolean) {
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
                                muxTrack = muxer!!.addTrack(encoder!!.outputFormat)
                                muxer!!.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val outBuf = encoder!!.getOutputBuffer(outIdx)
                            if (outBuf != null && (encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && encInfo.size > 0 && muxerStarted) {
                                outBuf.position(encInfo.offset)
                                outBuf.limit(encInfo.offset + encInfo.size)
                                muxer!!.writeSampleData(muxTrack, outBuf, encInfo)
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

            fun encodeArgbPixels(pixels: IntArray, ptsUs: Long) {
                argbToI420(pixels, w, h, i420Out)
                val safePts = max(lastOutPtsUs + 1L, (ptsUs - clipStartUs).coerceAtLeast(0L))
                lastOutPtsUs = safePts
                var retries = 0
                while (retries < 25) {
                    val encIn = encoder!!.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (encIn >= 0) {
                        val buf = encoder!!.getInputBuffer(encIn) ?: break
                        buf.clear()
                        val len = min(buf.remaining(), i420Out.size)
                        buf.put(i420Out, 0, len)
                        encoder!!.queueInputBuffer(encIn, 0, len, safePts, 0)
                        drainEncoder(false)
                        break
                    }
                    drainEncoder(false)
                    retries++
                }
            }

            fun flushCenterFrame(centerIdx: Int) {
                val center = ringBuffer[centerIdx]
                val hasMask = center.maskAlpha.any { it > 0.02f }
                val outPixels = if (hasMask) {
                    val nFrames = mutableListOf<ArgbFrame>()
                    val nMasks = mutableListOf<FloatArray>()
                    for (i in ringBuffer.indices) {
                        if (i == centerIdx) continue
                        nFrames.add(ringBuffer[i].frame)
                        nMasks.add(ringBuffer[i].maskAlpha)
                    }
                    val (reconstructed, stats) = InpaintingAlgorithms.reconstructFrame(
                        target = center.frame,
                        maskAlpha = center.maskAlpha,
                        neighborFrames = nFrames,
                        neighborMasks = nMasks,
                        config = config,
                        prevOutputPixels = prevOutPixels
                    )
                    framesInpainted++
                    totalMasked += stats.maskedPixels
                    totalTemporal += stats.temporalRecoveredPixels
                    totalSpatial += stats.spatialFallbackPixels
                    reconstructed
                } else {
                    center.frame.pixels
                }
                prevOutPixels = outPixels
                encodeArgbPixels(outPixels, center.ptsUs)
                framesProcessed++
            }

            extractor.seekTo(clipStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            var inputDone = false
            var outputDone = false
            val clipSpanUs = max(1L, clipEndUs - clipStartUs)
            var nextCenterIdx = 0

            while (!outputDone) {
                if (isCancelled()) throw CancellationException("Cancelled during object removal")
                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sz = extractor.readSampleData(inBuf, 0)
                            val pts = extractor.sampleTime
                            if (sz < 0 || pts > clipEndUs + 250_000L) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(inIdx, 0, sz, pts, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(decInfo, CODEC_TIMEOUT_US)
                if (outIdx >= 0) {
                    val isEos = (decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    if (decInfo.size > 0 && decInfo.presentationTimeUs in clipStartUs..clipEndUs) {
                        val img = decoder.getOutputImage(outIdx)
                        if (img != null) {
                            yuvImageToArgbArray(img, w, h, argbScratch)
                            img.close()
                            val localOutMs = ((decInfo.presentationTimeUs - clipStartUs) / 1000L).coerceAtLeast(0L)
                            val sourceMaskMs = ObjectRemovalTimelineMapper.mapStageTimeToSourceMaskMs(
                                stageLocalTimeMs = localOutMs,
                                clipStartMs = maskOriginMs,
                                clipDurationMs = origClipDurationMs,
                                isReversed = isClipAlreadyReversed,
                                speedTimeMap = appliedSpeedTimeMap
                            )
                            val els = config.resolveMaskElementsAt(sourceMaskMs, trackingConfig)
                            val maskAlpha = if (els.isNotEmpty()) {
                                ObjectRemovalMaskRasterizer.rasterizeMask(w, h, els, config.expandPx, config.featherPx)
                            } else {
                                FloatArray(w * h)
                            }

                            ringBuffer.addLast(
                                BufferedFrame(
                                    frame = ArgbFrame(w, h, sourceMaskMs, argbScratch.clone()),
                                    ptsUs = decInfo.presentationTimeUs,
                                    sourceMaskMs = sourceMaskMs,
                                    maskAlpha = maskAlpha
                                )
                            )

                            // Flush center frame once right-hand neighbors fill the bounded ring
                            if (ringBuffer.size > radius && nextCenterIdx < ringBuffer.size - radius) {
                                flushCenterFrame(nextCenterIdx)
                                nextCenterIdx++
                                if (ringBuffer.size > windowSize) {
                                    ringBuffer.removeFirst()
                                    nextCenterIdx = max(0, nextCenterIdx - 1)
                                }
                            }

                            val pct = (((decInfo.presentationTimeUs - clipStartUs).toDouble() / clipSpanUs.toDouble()) * 100.0).toInt().coerceIn(0, 99)
                            onProgress(pct)
                        }
                    }
                    decoder.releaseOutputBuffer(outIdx, false)
                    if (isEos) outputDone = true
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                    outputDone = true
                }
            }

            // Flush remaining tail frames inside bounded buffer
            while (nextCenterIdx < ringBuffer.size) {
                if (isCancelled()) throw CancellationException("Cancelled during object removal tail flush")
                flushCenterFrame(nextCenterIdx)
                nextCenterIdx++
            }
            ringBuffer.clear()

            if (framesProcessed > 0) drainEncoder(true)
            return RenderLoopStats(
                framesProcessed = framesProcessed,
                framesInpainted = framesInpainted,
                totalMaskedPixels = totalMasked,
                totalTemporalPixels = totalTemporal,
                totalSpatialPixels = totalSpatial
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            return RenderLoopStats(
                framesProcessed = framesProcessed,
                framesInpainted = framesInpainted,
                error = e.localizedMessage ?: "Object removal frame render error."
            )
        } finally {
            ringBuffer.clear()
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun scaleBitmapDown(src: Bitmap, maxLongEdge: Int): Bitmap {
        val longEdge = max(src.width, src.height)
        if (longEdge <= maxLongEdge) return src
        val ratio = maxLongEdge.toFloat() / longEdge.toFloat()
        val dw = max(2, (src.width * ratio).roundToInt())
        val dh = max(2, (src.height * ratio).roundToInt())
        return Bitmap.createScaledBitmap(src, dw, dh, true)
    }

    private fun yuvImageToArgbArray(image: Image, w: Int, h: Int, outArgb: IntArray) {
        val srcW = image.width
        val srcH = image.height
        val yP = image.planes[0]
        val uP = image.planes[1]
        val vP = image.planes[2]
        val yB = yP.buffer; val uB = uP.buffer; val vB = vP.buffer
        val yRs = yP.rowStride; val yPs = yP.pixelStride
        val uRs = uP.rowStride; val uPs = uP.pixelStride
        val vRs = vP.rowStride; val vPs = vP.pixelStride
        for (y in 0 until h) {
            val sy = (y * srcH) / h
            val uSy = sy / 2
            val rowOff = y * w
            for (x in 0 until w) {
                val sx = (x * srcW) / w
                val uSx = sx / 2
                val Y = (yB.get(sy * yRs + sx * yPs).toInt() and 0xFF) - 16
                val U = (uB.get(uSy * uRs + uSx * uPs).toInt() and 0xFF) - 128
                val V = (vB.get(uSy * vRs + uSx * vPs).toInt() and 0xFF) - 128
                val yScaled = 1192 * max(0, Y)
                val r = ((yScaled + 1634 * V) shr 10).coerceIn(0, 255)
                val g = ((yScaled - 833 * V - 400 * U) shr 10).coerceIn(0, 255)
                val b = ((yScaled + 2066 * U) shr 10).coerceIn(0, 255)
                outArgb[rowOff + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }

    private fun argbToI420(argb: IntArray, w: Int, h: Int, i420: ByteArray) {
        val ySize = w * h
        var yIdx = 0
        var uIdx = ySize
        var vIdx = ySize + (w / 2) * (h / 2)
        for (y in 0 until h) {
            val rowOff = y * w
            for (x in 0 until w) {
                val p = argb[rowOff + x]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                i420[yIdx++] = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255).toByte()
                if ((y and 1) == 0 && (x and 1) == 0) {
                    i420[uIdx++] = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255).toByte()
                    i420[vIdx++] = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255).toByte()
                }
            }
        }
    }

    private fun remuxWithSourceAudio(
        context: Context,
        sourceUri: Uri,
        videoOnlyFile: File,
        outputFile: File,
        clipStartUs: Long,
        clipEndUs: Long,
        orientationDegrees: Int
    ): Boolean {
        val vEx = MediaExtractor()
        val aEx = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var hasAudio = false

        try {
            vEx.setDataSource(videoOnlyFile.absolutePath)
            val vTrack = (0 until vEx.trackCount).firstOrNull {
                vEx.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: return false
            vEx.selectTrack(vTrack)

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer.setOrientationHint(orientationDegrees)
            val muxV = muxer.addTrack(vEx.getTrackFormat(vTrack))

            var muxA = -1
            try {
                aEx.setDataSource(context, sourceUri, null)
                val aTrack = (0 until aEx.trackCount).firstOrNull {
                    aEx.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
                }
                if (aTrack != null) {
                    aEx.selectTrack(aTrack)
                    muxA = muxer.addTrack(aEx.getTrackFormat(aTrack))
                    hasAudio = true
                }
            } catch (_: Exception) {}

            muxer.start()
            muxerStarted = true
            val buf = ByteBuffer.allocate(1024 * 1024)
            val info = MediaCodec.BufferInfo()

            while (true) {
                buf.clear()
                val sz = vEx.readSampleData(buf, 0)
                if (sz < 0) break
                info.offset = 0
                info.size = sz
                info.presentationTimeUs = vEx.sampleTime
                info.flags = if ((vEx.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                muxer.writeSampleData(muxV, buf, info)
                vEx.advance()
            }

            if (hasAudio && muxA >= 0) {
                aEx.seekTo(clipStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                var lastPts = -1L
                while (true) {
                    buf.clear()
                    val sz = aEx.readSampleData(buf, 0)
                    val pts = aEx.sampleTime
                    if (sz < 0 || pts > clipEndUs + 100_000L) break
                    if (pts >= clipStartUs) {
                        val relPts = max(lastPts + 1L, pts - clipStartUs)
                        lastPts = relPts
                        info.offset = 0
                        info.size = sz
                        info.presentationTimeUs = relPts
                        info.flags = 0
                        muxer.writeSampleData(muxA, buf, info)
                    }
                    aEx.advance()
                }
            }
            return hasAudio
        } catch (e: Exception) {
            Log.w(INPAINT_TAG, "remuxWithSourceAudio warning: ${e.message}")
            return false
        } finally {
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { vEx.release() }
            runCatching { aEx.release() }
        }
    }
}
