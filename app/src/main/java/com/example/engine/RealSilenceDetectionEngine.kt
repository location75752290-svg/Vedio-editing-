package com.example.engine

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Measured acoustic metrics for one decoded PCM analysis window.
 */
data class AudioWindowMetric(
    val startMs: Long,
    val endMs: Long,
    val rmsLinear: Float,
    val peakLinear: Float,
    val rmsDb: Float,
    val peakDb: Float
)

data class DetectedSilenceRegion(
    val startMs: Long,
    val endMs: Long,
    val rawStartMs: Long,
    val rawEndMs: Long,
    val avgRmsDb: Float,
    val peakDb: Float,
    val category: SmartCutCategory,
    val basis: SmartCutBasis,
    val confidence: Float
)

sealed class SilenceAnalysisResult {
    data class Success(
        val hasAudioTrack: Boolean,
        val sampleRate: Int,
        val channelCount: Int,
        val audioDurationMs: Long,
        val noiseFloorDb: Float,
        val chunksAnalyzed: Int,
        val regions: List<DetectedSilenceRegion>,
        val waveform: List<WaveformSample>,
        val warnings: List<String> = emptyList()
    ) : SilenceAnalysisResult()

    data class Cancelled(val message: String = "Silence analysis cancelled.") : SilenceAnalysisResult()
    data class Failed(val message: String, val cause: Throwable? = null) : SilenceAnalysisResult()
}

/**
 * Pure deterministic PCM acoustic analyzer (100% JVM-testable without MediaCodec).
 */
object PcmSilenceAnalyzer {

    private const val MIN_LINEAR = 1e-5f // -100 dBFS floor
    private const val MIN_DB = -100f

    fun linearToDb(linear: Float): Float {
        if (!linear.isFinite() || linear <= MIN_LINEAR) return MIN_DB
        return (20.0 * log10(linear.toDouble())).toFloat().coerceIn(MIN_DB, 0f)
    }

    /**
     * Converts interleaved PCM-16 bytes (mono, stereo, or multi-channel) into per-frame energy
     * values (`rms` over channels and `maxPeak` across channels) so one-sided stereo speech
     * is never misclassified as silence.
     */
    fun analyzePcm16Buffer(
        pcmBytes: ByteArray,
        byteCount: Int,
        sampleRate: Int,
        channelCount: Int,
        bufferStartTimeUs: Long,
        windowSizeMs: Long = 30L,
        byteOrder: ByteOrder = ByteOrder.LITTLE_ENDIAN
    ): List<AudioWindowMetric> {
        val safeRate = sampleRate.coerceAtLeast(1)
        val safeChannels = channelCount.coerceAtLeast(1)
        val bytesPerSample = 2
        val bytesPerFrame = safeChannels * bytesPerSample
        val usableBytes = min(byteCount, pcmBytes.size)
        val totalFrames = usableBytes / bytesPerFrame
        if (totalFrames <= 0) return emptyList()

        val framesPerWindow = max(1, ((safeRate * windowSizeMs.coerceIn(10L, 200L)) / 1000L).toInt())
        val metrics = mutableListOf<AudioWindowMetric>()

        var frameOffset = 0
        while (frameOffset < totalFrames) {
            val endFrame = min(totalFrames, frameOffset + framesPerWindow)
            val count = endFrame - frameOffset
            if (count <= 0) break

            var sumSq = 0.0
            var sampleCount = 0
            var maxAbs = 0f

            for (f in frameOffset until endFrame) {
                val frameByteBase = f * bytesPerFrame
                for (ch in 0 until safeChannels) {
                    val idx = frameByteBase + ch * bytesPerSample
                    val lo = pcmBytes[idx].toInt() and 0xFF
                    val hi = pcmBytes[idx + 1].toInt() and 0xFF
                    val rawShort = if (byteOrder == ByteOrder.LITTLE_ENDIAN) {
                        ((hi shl 8) or lo).toShort()
                    } else {
                        ((lo shl 8) or hi).toShort()
                    }
                    val norm = rawShort / 32768f
                    val absVal = abs(norm)
                    if (absVal > maxAbs) maxAbs = absVal
                    sumSq += norm * norm
                    sampleCount++
                }
            }

            val rms = if (sampleCount > 0) sqrt(sumSq / sampleCount).toFloat() else 0f
            val startUs = bufferStartTimeUs + (frameOffset.toLong() * 1_000_000L) / safeRate
            val endUs = bufferStartTimeUs + (endFrame.toLong() * 1_000_000L) / safeRate
            metrics.add(
                AudioWindowMetric(
                    startMs = (startUs / 1000L).coerceAtLeast(0L),
                    endMs = max((startUs / 1000L) + 1L, endUs / 1000L),
                    rmsLinear = rms,
                    peakLinear = maxAbs,
                    rmsDb = linearToDb(rms),
                    peakDb = linearToDb(maxAbs)
                )
            )
            frameOffset = endFrame
        }
        return metrics
    }

    /**
     * Estimates quiet noise floor using the 10th percentile of measured RMS dBFS windows.
     */
    fun estimateNoiseFloorDb(windows: List<AudioWindowMetric>): Float {
        if (windows.isEmpty()) return -60f
        val sorted = windows.map { it.rmsDb }.sorted()
        val idx = (sorted.size * 0.10f).toInt().coerceIn(0, sorted.lastIndex)
        return sorted[idx]
    }

    /**
     * Detects real silence, short pauses, and low-volume sections using hysteresis,
     * peak guard (prevents cutting quiet consonant spikes), minimum duration, and padding.
     */
    fun detectRegions(
        windows: List<AudioWindowMetric>,
        rawConfig: SilenceDetectionConfig,
        totalDurationMs: Long
    ): List<DetectedSilenceRegion> {
        if (windows.isEmpty() || !rawConfig.enabled) return emptyList()
        val config = rawConfig.normalized()
        val ordered = windows.sortedBy { it.startMs }

        // Hysteresis prevents cutting quiet speech tails: release threshold sits above entry threshold.
        val hysteresisDb = (1.5f + (1f - config.sensitivity) * 4.5f).coerceIn(1.5f, 6.0f)
        val silenceEnterDb = config.thresholdDb
        val silenceExitDb = (config.thresholdDb + hysteresisDb).coerceAtMost(-5f)
        val peakGuardDb = (config.thresholdDb + 9f).coerceAtMost(-3f)

        val regions = mutableListOf<DetectedSilenceRegion>()

        // Pass 1: Strict Silence (long silence + short pauses)
        var inSilence = false
        var runStartMs = 0L
        var runEndMs = 0L
        var rmsSumDb = 0.0
        var runPeakDb = MIN_DB
        var runCount = 0

        fun flushSilenceRun() {
            if (!inSilence || runCount == 0) return
            val rawDur = runEndMs - runStartMs
            val minNeeded = if (config.detectShortPauses) min(config.minSilenceDurationMs, config.shortPauseMinMs) else config.minSilenceDurationMs
            if (rawDur >= minNeeded) {
                val safeTotal = max(totalDurationMs, runEndMs)
                val paddedStart = (runStartMs + config.prePaddingMs).coerceIn(0L, safeTotal)
                val paddedEnd = (runEndMs - config.postPaddingMs).coerceIn(0L, safeTotal)
                if (paddedEnd > paddedStart && (paddedEnd - paddedStart) >= 50L) {
                    val avgDb = (rmsSumDb / runCount).toFloat()
                    val cat = when {
                        rawDur >= config.longSilenceThresholdMs -> SmartCutCategory.LONG_SILENCE
                        rawDur >= config.minSilenceDurationMs -> SmartCutCategory.LONG_SILENCE
                        else -> SmartCutCategory.SHORT_PAUSE
                    }
                    // Measured confidence strictly reflects how far below threshold the audio stayed.
                    val marginBelow = (silenceEnterDb - avgDb).coerceAtLeast(0f)
                    val durFactor = (rawDur.toFloat() / config.longSilenceThresholdMs.coerceAtLeast(200L)).coerceIn(0.3f, 1f)
                    val confidence = (0.50f + (marginBelow / 30f).coerceIn(0f, 0.35f) + durFactor * 0.15f).coerceIn(0.35f, 0.99f)
                    regions.add(
                        DetectedSilenceRegion(
                            startMs = paddedStart,
                            endMs = paddedEnd,
                            rawStartMs = runStartMs,
                            rawEndMs = runEndMs,
                            avgRmsDb = avgDb,
                            peakDb = runPeakDb,
                            category = cat,
                            basis = SmartCutBasis.MEASURED_SILENCE,
                            confidence = confidence
                        )
                    )
                }
            }
            inSilence = false
            rmsSumDb = 0.0
            runPeakDb = MIN_DB
            runCount = 0
        }

        // Tolerance for variable audio buffer timestamps (e.g. VFR gaps > 120ms break a continuous run)
        val maxGapMs = max(150L, config.windowSizeMs * 4L)
        for (w in ordered) {
            if (inSilence && w.startMs - runEndMs > maxGapMs) {
                flushSilenceRun()
            }
            val quietByRms = if (inSilence) w.rmsDb <= silenceExitDb else w.rmsDb <= silenceEnterDb
            val noSharpPeak = w.peakDb <= peakGuardDb
            val isQuiet = quietByRms && noSharpPeak

            if (isQuiet) {
                if (!inSilence) {
                    inSilence = true
                    runStartMs = w.startMs
                    rmsSumDb = 0.0
                    runPeakDb = MIN_DB
                    runCount = 0
                }
                runEndMs = max(runEndMs, w.endMs)
                rmsSumDb += w.rmsDb.toDouble()
                runPeakDb = max(runPeakDb, w.peakDb)
                runCount++
            } else if (inSilence) {
                flushSilenceRun()
            }
        }
        flushSilenceRun()

        // Pass 2: Low-Volume sections (above silence threshold but below threshold + margin)
        if (config.detectLowVolume) {
            val lowVolCeilingDb = (config.thresholdDb + config.lowVolumeMarginDb).coerceAtMost(-4f)
            var inLow = false
            var lStart = 0L
            var lEnd = 0L
            var lSum = 0.0
            var lPeak = MIN_DB
            var lCount = 0

            fun flushLowRun() {
                if (!inLow || lCount == 0) return
                val rawDur = lEnd - lStart
                if (rawDur >= config.minSilenceDurationMs) {
                    val overlapsSilence = regions.any { r -> r.rawStartMs <= lEnd && r.rawEndMs >= lStart && (min(r.rawEndMs, lEnd) - max(r.rawStartMs, lStart)) > rawDur * 0.5f }
                    if (!overlapsSilence) {
                        val safeTotal = max(totalDurationMs, lEnd)
                        val paddedStart = (lStart + config.prePaddingMs).coerceIn(0L, safeTotal)
                        val paddedEnd = (lEnd - config.postPaddingMs).coerceIn(0L, safeTotal)
                        if (paddedEnd - paddedStart >= 80L) {
                            val avgDb = (lSum / lCount).toFloat()
                            val proximity = (1f - ((avgDb - silenceEnterDb) / config.lowVolumeMarginDb.coerceAtLeast(1f)).coerceIn(0f, 1f))
                            val conf = (0.42f + proximity * 0.35f).coerceIn(0.35f, 0.85f)
                            regions.add(
                                DetectedSilenceRegion(
                                    startMs = paddedStart,
                                    endMs = paddedEnd,
                                    rawStartMs = lStart,
                                    rawEndMs = lEnd,
                                    avgRmsDb = avgDb,
                                    peakDb = lPeak,
                                    category = SmartCutCategory.LOW_VOLUME,
                                    basis = SmartCutBasis.MEASURED_LOW_VOLUME,
                                    confidence = conf
                                )
                            )
                        }
                    }
                }
                inLow = false
                lSum = 0.0
                lPeak = MIN_DB
                lCount = 0
            }

            for (w in ordered) {
                if (inLow && w.startMs - lEnd > maxGapMs) {
                    flushLowRun()
                }
                val isLow = w.rmsDb > silenceEnterDb && w.rmsDb <= lowVolCeilingDb
                if (isLow) {
                    if (!inLow) {
                        inLow = true
                        lStart = w.startMs
                        lSum = 0.0
                        lPeak = MIN_DB
                        lCount = 0
                    }
                    lEnd = max(lEnd, w.endMs)
                    lSum += w.rmsDb.toDouble()
                    lPeak = max(lPeak, w.peakDb)
                    lCount++
                } else if (inLow) {
                    flushLowRun()
                }
            }
            flushLowRun()
        }

        return regions.sortedWith(compareBy<DetectedSilenceRegion> { it.startMs }.thenBy { it.endMs })
    }

    /**
     * Downsamples window metrics into real waveform bins for timeline rendering.
     */
    fun downsampleWaveform(
        windows: List<AudioWindowMetric>,
        targetBins: Int = 200
    ): List<WaveformSample> {
        if (windows.isEmpty()) return emptyList()
        val ordered = windows.sortedBy { it.startMs }
        val bins = targetBins.coerceIn(16, 400)
        if (ordered.size <= bins) {
            return ordered.map { w ->
                WaveformSample(
                    timeMs = w.startMs,
                    rmsDb = w.rmsDb,
                    rmsNorm = w.rmsLinear.coerceIn(0f, 1f),
                    peakNorm = w.peakLinear.coerceIn(0f, 1f)
                )
            }
        }
        val groupSize = ordered.size.toFloat() / bins.toFloat()
        return (0 until bins).map { i ->
            val lo = (i * groupSize).toInt().coerceIn(0, ordered.lastIndex)
            val hi = max(lo + 1, ((i + 1) * groupSize).toInt()).coerceAtMost(ordered.size)
            val slice = ordered.subList(lo, hi)
            WaveformSample(
                timeMs = slice.first().startMs,
                rmsDb = slice.map { it.rmsDb }.average().toFloat(),
                rmsNorm = slice.maxOf { it.rmsLinear }.coerceIn(0f, 1f),
                peakNorm = slice.maxOf { it.peakLinear }.coerceIn(0f, 1f)
            )
        }
    }
}

/**
 * Decodes real audio tracks via MediaExtractor + MediaCodec and detects real silence / pauses / low-volume gaps.
 */
object RealSilenceDetectionEngine {

    private const val TIMEOUT_US = 10_000L

    suspend fun analyzeAudioTrack(
        context: Context,
        sourceUri: Uri,
        config: SilenceDetectionConfig,
        startMs: Long = 0L,
        endMs: Long = -1L,
        isCancelled: () -> Boolean = { false },
        onProgress: (percent: Int, message: String) -> Unit = { _, _ -> }
    ): SilenceAnalysisResult = withContext(Dispatchers.IO) {
        val safeConfig = config.normalized()
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        val windows = mutableListOf<AudioWindowMetric>()
        val warnings = mutableListOf<String>()
        var chunks = 0

        try {
            extractor.setDataSource(context, sourceUri, null)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }

            if (audioTrackIndex < 0 || audioFormat == null) {
                return@withContext SilenceAnalysisResult.Success(
                    hasAudioTrack = false,
                    sampleRate = 0,
                    channelCount = 0,
                    audioDurationMs = 0L,
                    noiseFloorDb = -100f,
                    chunksAnalyzed = 0,
                    regions = emptyList(),
                    waveform = emptyList(),
                    warnings = listOf("Source media has no audio track. Only scene detection is available.")
                )
            }

            val mime = audioFormat.getString(MediaFormat.KEY_MIME)
                ?: return@withContext SilenceAnalysisResult.Failed("Audio track missing MIME type.")
            val durationUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                audioFormat.getLong(MediaFormat.KEY_DURATION)
            } else 0L
            val clipStartUs = (startMs.coerceAtLeast(0L)) * 1000L
            val clipEndUs = if (endMs > startMs) endMs * 1000L else durationUs.coerceAtLeast(clipStartUs + 1_000_000L)
            val spanUs = (clipEndUs - clipStartUs).coerceAtLeast(1_000L)

            extractor.selectTrack(audioTrackIndex)
            if (clipStartUs > 0L) {
                extractor.seekTo(clipStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            val decoder = MediaCodec.createDecoderByType(mime)
            codec = decoder
            decoder.configure(audioFormat, null, null, 0)
            decoder.start()

            var sampleRate = if (audioFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
            var channelCount = if (audioFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 1
            var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var lastReportedPct = -1
            var scratch = ByteArray(0)

            while (!outputDone) {
                currentCoroutineContext().ensureActive()
                if (isCancelled()) {
                    return@withContext SilenceAnalysisResult.Cancelled()
                }

                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            val sampleTimeUs = extractor.sampleTime
                            if (sampleSize < 0 || (endMs > startMs && sampleTimeUs > clipEndUs + 250_000L)) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(inIdx, 0, sampleSize, sampleTimeUs.coerceAtLeast(0L), 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(info, TIMEOUT_US)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = decoder.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(1)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        }
                        if (pcmEncoding != AudioFormat.ENCODING_PCM_16BIT) {
                            warnings.add("Decoder returned non-16-bit PCM encoding ($pcmEncoding); results may be limited.")
                        }
                    }
                    outIdx >= 0 -> {
                        if (info.size > 0 && pcmEncoding == AudioFormat.ENCODING_PCM_16BIT) {
                            val outBuf = decoder.getOutputBuffer(outIdx)
                            if (outBuf != null) {
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                if (scratch.size < info.size) scratch = ByteArray(info.size)
                                outBuf.get(scratch, 0, info.size)
                                val ptsUs = info.presentationTimeUs.coerceAtLeast(0L)
                                if (ptsUs >= clipStartUs && (endMs <= startMs || ptsUs <= clipEndUs)) {
                                    val chunkMetrics = PcmSilenceAnalyzer.analyzePcm16Buffer(
                                        pcmBytes = scratch,
                                        byteCount = info.size,
                                        sampleRate = sampleRate,
                                        channelCount = channelCount,
                                        bufferStartTimeUs = ptsUs,
                                        windowSizeMs = safeConfig.windowSizeMs,
                                        byteOrder = ByteOrder.LITTLE_ENDIAN
                                    )
                                    windows.addAll(chunkMetrics)
                                    chunks++
                                }
                                val pct = (((ptsUs - clipStartUs).coerceAtLeast(0L) * 100L) / spanUs).toInt().coerceIn(0, 99)
                                if (pct >= lastReportedPct + 5) {
                                    lastReportedPct = pct
                                    onProgress(pct, "Decoding audio PCM ($pct%)...")
                                }
                            }
                        }
                        decoder.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            val totalDurMs = if (endMs > startMs) {
                endMs
            } else {
                max(durationUs / 1000L, windows.maxOfOrNull { it.endMs } ?: 0L)
            }
            val noiseFloor = PcmSilenceAnalyzer.estimateNoiseFloorDb(windows)
            val regions = PcmSilenceAnalyzer.detectRegions(windows, safeConfig, totalDurMs)
            val waveform = PcmSilenceAnalyzer.downsampleWaveform(windows, targetBins = 200)
            onProgress(100, "Audio analysis complete (${regions.size} region(s)).")

            SilenceAnalysisResult.Success(
                hasAudioTrack = true,
                sampleRate = sampleRate,
                channelCount = channelCount,
                audioDurationMs = totalDurMs,
                noiseFloorDb = noiseFloor,
                chunksAnalyzed = chunks,
                regions = regions,
                waveform = waveform,
                warnings = warnings
            )
        } catch (ce: CancellationException) {
            SilenceAnalysisResult.Cancelled()
        } catch (e: Exception) {
            SilenceAnalysisResult.Failed(
                message = "Audio silence scan failed: ${e.localizedMessage ?: e.javaClass.simpleName}",
                cause = e
            )
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}
