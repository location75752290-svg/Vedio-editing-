package com.example.engine

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max

sealed class SerpSmartCutAnalysisOutcome {
    data class Success(
        val config: SmartCutConfig,
        val summary: SmartCutAnalysisSummary,
        val segments: List<SmartCutSegment>
    ) : SerpSmartCutAnalysisOutcome()

    data class Cancelled(val message: String = "Smart Cut analysis cancelled.") : SerpSmartCutAnalysisOutcome()
    data class Failed(val message: String, val cause: Throwable? = null) : SerpSmartCutAnalysisOutcome()
}

/**
 * Combines real acoustic PCM silence analysis and real decoded video frame scene detection
 * into editable, transparently labeled Smart Cut proposals.
 *
 * IMPORTANT: StoryForge does NOT perform semantic speech/filler-word understanding here.
 * Every proposal is explicitly tagged as MEASURED_SILENCE, MEASURED_LOW_VOLUME,
 * DETECTED_SCENE_CHANGE, or HEURISTIC_SUGGESTION, and defaults to UNSELECTED until approved by the user.
 */
object SerpSmartCutAnalyzer {

    /**
     * Pure deterministic combiner (100% JVM-testable).
     * Never marks any detected segment as pre-deleted or applied automatically.
     */
    fun combineAnalysisOutputs(
        silenceResult: SilenceAnalysisResult.Success?,
        sceneResult: SceneAnalysisResult.Success?,
        elapsedMs: Long = 0L,
        preserveManualSegments: List<SmartCutSegment> = emptyList()
    ): Pair<SmartCutAnalysisSummary, List<SmartCutSegment>> {
        val segments = mutableListOf<SmartCutSegment>()
        val warnings = mutableListOf<String>()

        silenceResult?.let { s ->
            warnings.addAll(s.warnings)
            s.regions.forEach { reg ->
                val label = when (reg.category) {
                    SmartCutCategory.LONG_SILENCE -> "Long Silence (${formatSmartCutMs(reg.endMs - reg.startMs)})"
                    SmartCutCategory.SHORT_PAUSE -> "Short Pause (${formatSmartCutMs(reg.endMs - reg.startMs)})"
                    SmartCutCategory.LOW_VOLUME -> "Low Volume (${String.format("%.1f", reg.avgRmsDb)} dBFS)"
                    else -> reg.category.label
                }
                val detail = "RMS ${String.format("%.1f", reg.avgRmsDb)} dBFS • Peak ${String.format("%.1f", reg.peakDb)} dBFS (raw ${formatSmartCutMs(reg.rawStartMs)}–${formatSmartCutMs(reg.rawEndMs)})"
                segments.add(
                    SmartCutSegment(
                        startMs = reg.startMs,
                        endMs = reg.endMs,
                        rawStartMs = reg.rawStartMs,
                        rawEndMs = reg.rawEndMs,
                        category = reg.category,
                        basis = reg.basis,
                        label = label,
                        detail = detail,
                        confidence = reg.confidence.coerceIn(0f, 1f),
                        measuredRmsDb = reg.avgRmsDb,
                        measuredPeakDb = reg.peakDb,
                        isSelectedForCut = false, // Never auto-cut without user approval
                        isApplied = false,
                        isManual = false
                    )
                )
            }

            // Heuristic repeated-pause rhythm suggestion (strictly based on measured gaps — NO semantic speech claims)
            val measuredPauses = s.regions.filter {
                it.category == SmartCutCategory.LONG_SILENCE || it.category == SmartCutCategory.SHORT_PAUSE
            }.sortedBy { it.startMs }
            if (measuredPauses.size >= 3) {
                val sortedDurs = measuredPauses.map { (it.endMs - it.startMs).coerceAtLeast(1L) }.sorted()
                val medianDur = sortedDurs[sortedDurs.size / 2].toFloat()
                val intervals = measuredPauses.zipWithNext { a, b -> (b.startMs - a.startMs).coerceAtLeast(0L) }
                val avgInterval = intervals.average().toFloat()
                for (i in measuredPauses.indices) {
                    val reg = measuredPauses[i]
                    val dur = (reg.endMs - reg.startMs).coerceAtLeast(1L)
                    val isRhythmicRepeat = if (i > 0 && avgInterval > 800f) {
                        val gap = (reg.startMs - measuredPauses[i - 1].startMs).toFloat()
                        abs(gap - avgInterval) <= avgInterval * 0.28f
                    } else false
                    val isOutlierLong = dur > max(1800f, medianDur * 1.6f)
                    if (isOutlierLong && isRhythmicRepeat) {
                        val idx = segments.indexOfFirst { it.startMs == reg.startMs && it.endMs == reg.endMs }
                        if (idx >= 0) {
                            segments[idx] = segments[idx].copy(
                                category = SmartCutCategory.REPEATED_PAUSE_SUGGESTION,
                                basis = SmartCutBasis.HEURISTIC_SUGGESTION,
                                label = "Repeated Long Pause (${formatSmartCutMs(dur)})",
                                detail = "Heuristic: recurring gap >1.6× median pause (not speech meaning). RMS ${String.format("%.1f", reg.avgRmsDb)} dBFS",
                                confidence = (reg.confidence * 0.85f).coerceIn(0.35f, 0.90f),
                                isSelectedForCut = false
                            )
                        }
                    }
                }
            }
        }

        sceneResult?.let { v ->
            warnings.addAll(v.warnings)
            v.output.boundaries.forEach { b ->
                val tag = if (b.isGradualTransition) "Gradual Transition" else "Scene Cut"
                val detail = if (b.isGradualTransition) {
                    "Dissolve/fade ${formatSmartCutMs(b.transitionStartMs)}–${formatSmartCutMs(b.transitionEndMs)} • Hist ${(b.histogramDiff * 100).toInt()}% • Diff ${(b.pixelDiff * 100).toInt()}%"
                } else {
                    "Hist ${(b.histogramDiff * 100).toInt()}% • Pixel ${(b.pixelDiff * 100).toInt()}%"
                }
                segments.add(
                    SmartCutSegment(
                        startMs = b.timeMs,
                        endMs = (b.timeMs + 1L),
                        rawStartMs = b.transitionStartMs,
                        rawEndMs = b.transitionEndMs,
                        category = SmartCutCategory.SCENE_TRANSITION,
                        basis = SmartCutBasis.DETECTED_SCENE_CHANGE,
                        label = "$tag at ${formatSmartCutMs(b.timeMs)}",
                        detail = detail,
                        confidence = b.confidence.coerceIn(0f, 1f),
                        visualDiffScore = (b.histogramDiff * 0.62f + b.pixelDiff * 0.38f).coerceIn(0f, 1f),
                        isSelectedForCut = false,
                        isApplied = false,
                        isManual = false
                    )
                )
            }
        }

        // Preserve any manual user-authored cuts across re-analysis
        segments.addAll(preserveManualSegments.filter { it.isManual })

        val sortedSegments = segments.sortedWith(compareBy<SmartCutSegment> { it.startMs }.thenBy { it.endMs })
        val summary = SmartCutAnalysisSummary(
            hasAudioTrack = silenceResult?.hasAudioTrack ?: false,
            audioSampleRate = silenceResult?.sampleRate ?: 0,
            audioChannels = silenceResult?.channelCount ?: 0,
            audioDurationMs = silenceResult?.audioDurationMs ?: 0L,
            videoDurationMs = max(sceneResult?.videoDurationMs ?: 0L, silenceResult?.audioDurationMs ?: 0L),
            noiseFloorDb = silenceResult?.noiseFloorDb ?: -100f,
            framesAnalyzed = sceneResult?.output?.framesAnalyzed ?: 0,
            flashFramesRejected = sceneResult?.output?.flashFramesRejected ?: 0,
            audioChunksAnalyzed = silenceResult?.chunksAnalyzed ?: 0,
            analysisElapsedMs = elapsedMs.coerceAtLeast(0L),
            warnings = warnings.distinct(),
            waveform = silenceResult?.waveform ?: emptyList(),
            sceneBoundaries = sceneResult?.output?.boundaries ?: emptyList()
        )
        return summary to sortedSegments
    }

    suspend fun analyzeClip(
        context: Context,
        sourceUri: Uri,
        baseConfig: SmartCutConfig,
        startMs: Long = 0L,
        endMs: Long = -1L,
        isCancelled: () -> Boolean = { false },
        onProgress: (percent: Int, phase: String, status: SmartCutRunState) -> Unit = { _, _, _ -> }
    ): SerpSmartCutAnalysisOutcome = withContext(Dispatchers.IO) {
        val t0 = System.currentTimeMillis()
        val silCfg = baseConfig.silenceConfig.normalized()
        val scnCfg = baseConfig.sceneConfig.normalized()

        if (!silCfg.enabled && !scnCfg.enabled) {
            return@withContext SerpSmartCutAnalysisOutcome.Failed(
                "Enable Silence Detection or Scene Detection before analyzing."
            )
        }

        try {
            var silenceOut: SilenceAnalysisResult.Success? = null
            if (silCfg.enabled) {
                val silShare = if (scnCfg.enabled) 55 else 95
                onProgress(2, "Starting real PCM audio silence analysis...", SmartCutRunState.ANALYZING_AUDIO)
                val res = RealSilenceDetectionEngine.analyzeAudioTrack(
                    context = context,
                    sourceUri = sourceUri,
                    config = silCfg,
                    startMs = startMs,
                    endMs = endMs,
                    isCancelled = isCancelled,
                    onProgress = { pct, msg ->
                        val scaled = (pct * silShare / 100f).toInt().coerceIn(0, silShare)
                        onProgress(scaled, msg, SmartCutRunState.ANALYZING_AUDIO)
                    }
                )
                when (res) {
                    is SilenceAnalysisResult.Success -> silenceOut = res
                    is SilenceAnalysisResult.Cancelled -> return@withContext SerpSmartCutAnalysisOutcome.Cancelled(res.message)
                    is SilenceAnalysisResult.Failed -> return@withContext SerpSmartCutAnalysisOutcome.Failed(res.message, res.cause)
                }
            }

            var sceneOut: SceneAnalysisResult.Success? = null
            if (scnCfg.enabled) {
                val startPct = if (silCfg.enabled) 55 else 2
                val scnShare = 95 - startPct
                onProgress(startPct, "Scanning video frames for scene boundaries...", SmartCutRunState.ANALYZING_VIDEO)
                val res = RealSceneDetectionEngine.detectScenes(
                    context = context,
                    sourceUri = sourceUri,
                    config = scnCfg,
                    startMs = startMs,
                    endMs = endMs,
                    isCancelled = isCancelled,
                    onProgress = { pct, msg ->
                        val scaled = startPct + (pct * scnShare / 100f).toInt().coerceIn(0, scnShare)
                        onProgress(scaled, msg, SmartCutRunState.ANALYZING_VIDEO)
                    }
                )
                when (res) {
                    is SceneAnalysisResult.Success -> sceneOut = res
                    is SceneAnalysisResult.Cancelled -> return@withContext SerpSmartCutAnalysisOutcome.Cancelled(res.message)
                    is SceneAnalysisResult.Failed -> return@withContext SerpSmartCutAnalysisOutcome.Failed(res.message, res.cause)
                }
            }

            val elapsed = System.currentTimeMillis() - t0
            val existingManual = baseConfig.segments.filter { it.isManual }
            val (summary, segments) = combineAnalysisOutputs(
                silenceResult = silenceOut,
                sceneResult = sceneOut,
                elapsedMs = elapsed,
                preserveManualSegments = existingManual
            )
            val cutCount = segments.count { it.category != SmartCutCategory.SCENE_TRANSITION && !it.isApplied }
            val sceneCount = summary.sceneBoundaries.size
            val statusMsg = "Found $cutCount cut suggestion(s), $sceneCount scene boundary(ies) in ${elapsed}ms. Nothing deleted — review & select to apply."
            val updatedConfig = baseConfig.copy(
                silenceConfig = silCfg,
                sceneConfig = scnCfg,
                segments = segments,
                summary = summary,
                lastStatus = SmartCutRunState.COMPLETED,
                lastStatusMessage = statusMsg
            )
            onProgress(100, statusMsg, SmartCutRunState.COMPLETED)
            SerpSmartCutAnalysisOutcome.Success(updatedConfig, summary, segments)
        } catch (ce: CancellationException) {
            SerpSmartCutAnalysisOutcome.Cancelled()
        } catch (e: Exception) {
            SerpSmartCutAnalysisOutcome.Failed(
                message = "Smart Cut analysis failed: ${e.localizedMessage ?: e.javaClass.simpleName}",
                cause = e
            )
        }
    }
}
