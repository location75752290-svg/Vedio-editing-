package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.example.domain.model.BroadcastProductionProject
import com.example.domain.model.MatchTacticalSession
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * State/outcome of a real Media3 1.5.1 Cricket Pro broadcast MP4 export.
 *
 * [Succeeded] is ONLY emitted after the output MP4 exists on disk, has size > 0, and passes
 * [VideoAssetValidator.validateVideoFile].
 */
sealed class CricketBroadcastExportState {
    data object Idle : CricketBroadcastExportState()
    data class Exporting(val statusMessage: String, val outputPath: String) : CricketBroadcastExportState()
    data class Succeeded(
        val outputFile: File,
        val outputUri: String,
        val durationMs: Long,
        val width: Int,
        val height: Int,
        val sizeBytes: Long
    ) : CricketBroadcastExportState() {
        val resolutionLabel: String get() = if (width > 0 && height > 0) "${width}x${height}" else "Unknown"
    }
    data class Failed(
        val reason: String,
        val deletedCorruptOutput: Boolean = false
    ) : CricketBroadcastExportState()
}

/**
 * Handle for cancelling an active Media3 Transformer broadcast export cleanly.
 */
interface CricketBroadcastExportHandle {
    fun cancel()
}

/**
 * Options controlling which broadcast graphics are composited onto the exported video overlay.
 */
data class CricketBroadcastOverlayOptions(
    val includeScoreboard: Boolean = true,
    val includeLowerThirdGraphic: Boolean = true,
    val includeCommentaryTicker: Boolean = true
)

/**
 * Result of exporting a plain-text tactical summary file.
 */
sealed class TacticalReportExportResult {
    data class Succeeded(val file: File, val sizeBytes: Long) : TacticalReportExportResult()
    data class Failed(val reason: String) : TacticalReportExportResult()
}

/**
 * Real Media3 1.5.1 Transformer broadcast exporter and overlay renderer for Cricket Pro (Stage 10.7).
 *
 * Guarantees:
 * - Original source media is opened read-only and never overwritten or deleted.
 * - Export outputs are written to a dedicated app-managed directory (`filesDir/cricket_exports`).
 * - Every completed MP4 is strictly validated with [VideoAssetValidator.validateVideoFile] before
 *   reporting [CricketBroadcastExportState.Succeeded]. Invalid/corrupt outputs are deleted.
 */
object CricketBroadcastExporter {

    private const val EXPORT_DIR_NAME = "cricket_exports"
    private const val REPORT_DIR_NAME = "cricket_reports"

    /**
     * Probes real source video display dimensions (accounting for 90°/270° rotation metadata)
     * so exported broadcast overlays match the source aspect ratio without stretching or clipping.
     * Falls back to `1280 to 720` when metadata cannot be read (e.g. headless tests or unsupported URI).
     */
    fun probeVideoDimensions(context: Context, uriString: String): Pair<Int, Int> {
        if (uriString.isBlank()) return 1280 to 720
        val parsedUri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return 1280 to 720
        val retriever = MediaMetadataRetriever()
        return try {
            if (parsedUri.scheme == "file") {
                val path = parsedUri.path.orEmpty()
                if (path.isBlank()) return 1280 to 720
                retriever.setDataSource(path)
            } else {
                retriever.setDataSource(context, parsedUri)
            }
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rawW <= 0 || rawH <= 0) return 1280 to 720

            val displayW = if (rotation == 90 || rotation == 270) rawH else rawW
            val displayH = if (rotation == 90 || rotation == 270) rawW else rawH
            val maxSide = maxOf(displayW, displayH)
            val downscale = if (maxSide > 1920) 1920f / maxSide else 1f
            val scaledW = ((displayW * downscale).toInt() / 2) * 2
            val scaledH = ((displayH * downscale).toInt() / 2) * 2
            if (scaledW < 180 || scaledH < 180) 1280 to 720 else scaledW to scaledH
        } catch (_: Exception) {
            1280 to 720
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Renders a transparent ARGB_8888 broadcast overlay bitmap containing the scoreboard bug,
     * optional lower-third graphic card, and optional latest commentary ticker.
     *
     * Supports both landscape (e.g. 1280x720) and portrait (e.g. 720x1280) video dimensions
     * without clipping or text overlap. Note: the overlay is a static snapshot burned into the
     * video stream; graphic `animationType` / `durationSeconds` metadata are not animated per-frame.
     */
    fun renderScoreboardOverlayBitmap(
        project: BroadcastProductionProject,
        width: Int = 1280,
        height: Int = 720,
        options: CricketBroadcastOverlayOptions = CricketBroadcastOverlayOptions()
    ): Bitmap {
        val safeW = width.coerceAtLeast(180)
        val safeH = height.coerceAtLeast(180)
        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val isPortrait = safeH > safeW
        val scale = if (isPortrait) {
            (safeW / 720f).coerceIn(0.45f, 1.8f)
        } else {
            (safeW / 1280f).coerceIn(0.4f, 1.8f)
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (2.5f * scale).coerceAtLeast(1f)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (if (isPortrait) 22f else 24f) * scale
            textSize = textSize.coerceAtLeast(10f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B8C4D4")
            textSize = ((if (isPortrait) 16f else 18f) * scale).coerceAtLeast(8f)
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5FF")
            textSize = ((if (isPortrait) 18f else 20f) * scale).coerceAtLeast(9f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val scorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E676")
            textSize = ((if (isPortrait) 32f else 36f) * scale).coerceAtLeast(12f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        fun fitText(text: String, paint: Paint, maxWidth: Float): String {
            if (text.isEmpty() || maxWidth <= 0f) return ""
            val count = paint.breakText(text, true, maxWidth, null)
            return if (count >= text.length) text else text.take((count - 1).coerceAtLeast(1)) + "…"
        }

        val pad = (if (isPortrait) 22f else 28f) * scale
        val radius = 14f * scale
        val contentMaxW = (safeW - pad * 2f).coerceAtLeast(120f)

        // 1. Optional Top-Left Broadcast Graphic Card (clamped to frame width)
        val graphic = project.graphicsLibrary.lastOrNull()
        if (options.includeLowerThirdGraphic && graphic != null) {
            val cardW = (520f * scale).coerceAtMost(contentMaxW)
            val cardH = (if (graphic.subtitle.isNotBlank()) 92f else 72f) * scale
            val cardRect = RectF(pad, pad, pad + cardW, pad + cardH)
            bgPaint.color = Color.argb(215, 16, 19, 25)
            canvas.drawRoundRect(cardRect, radius, radius, bgPaint)
            borderPaint.color = Color.parseColor("#FF4081")
            canvas.drawRoundRect(cardRect, radius, radius, borderPaint)

            val textMaxW = (cardRect.width() - 36f * scale).coerceAtLeast(40f)
            accentPaint.color = Color.parseColor("#FF4081")
            canvas.drawText(
                fitText(graphic.type.uppercase(Locale.US), accentPaint, textMaxW),
                cardRect.left + 18f * scale,
                cardRect.top + 30f * scale,
                accentPaint
            )
            canvas.drawText(
                fitText(graphic.title, titlePaint, textMaxW),
                cardRect.left + 18f * scale,
                cardRect.top + 58f * scale,
                titlePaint
            )
            if (graphic.subtitle.isNotBlank()) {
                canvas.drawText(
                    fitText(graphic.subtitle, subPaint, textMaxW),
                    cardRect.left + 18f * scale,
                    cardRect.top + 80f * scale,
                    subPaint
                )
            }
            accentPaint.color = Color.parseColor("#00E5FF")
        }

        // 2. Bottom Scoreboard Bug
        val sb = project.scoreboard
        val hasTicker = options.includeCommentaryTicker && project.commentaryLog.isNotEmpty()
        val tickerH = 38f * scale
        val bottomMargin = if (hasTicker) pad + tickerH + 8f * scale else pad

        if (options.includeScoreboard) {
            val teamLabel = sb.battingTeam.ifBlank { sb.teamHome.ifBlank { "MATCH" } }.uppercase(Locale.US)
            val vsLabel = if (sb.teamHome.isNotBlank() && sb.teamAway.isNotBlank()) {
                "${sb.teamHome} vs ${sb.teamAway} • ${sb.format.name}"
            } else {
                sb.format.displayName
            }
            val playersLine = listOfNotNull(
                sb.batsman1.takeIf { it.isNotBlank() },
                sb.batsman2.takeIf { it.isNotBlank() }
            ).joinToString(" & ").ifBlank { "Batters not set" }
            val scoreText = "${sb.runs}/${sb.wickets}"
            val rrText = String.format(Locale.US, "CRR %.2f", sb.currentRunRate)
            val secondaryLine = if (sb.targetScore > 0) {
                String.format(Locale.US, "REQ %.2f • TGT %d", sb.requiredRunRate, sb.targetScore)
            } else if (sb.currentBowler.isNotBlank()) {
                "Bowl: ${sb.currentBowler}"
            } else {
                ""
            }

            if (isPortrait) {
                val barH = 128f * scale
                val barRect = RectF(pad, (safeH - bottomMargin - barH).coerceAtLeast(pad), safeW - pad, safeH - bottomMargin)
                bgPaint.color = Color.argb(228, 10, 13, 20)
                canvas.drawRoundRect(barRect, radius, radius, bgPaint)
                borderPaint.color = Color.parseColor("#00E5FF")
                canvas.drawRoundRect(barRect, radius, radius, borderPaint)

                val innerLeft = barRect.left + 18f * scale
                val innerRight = barRect.right - 18f * scale
                val innerW = (innerRight - innerLeft).coerceAtLeast(80f)

                val scoreW = scorePaint.measureText(scoreText)
                canvas.drawText(
                    fitText(teamLabel, accentPaint, (innerW - scoreW - 14f * scale).coerceAtLeast(40f)),
                    innerLeft,
                    barRect.top + 36f * scale,
                    accentPaint
                )
                canvas.drawText(scoreText, innerRight - scoreW, barRect.top + 42f * scale, scorePaint)

                val oversText = "OV ${sb.formattedOvers} • INN ${sb.innings}"
                val oversW = subPaint.measureText(oversText)
                canvas.drawText(
                    fitText(vsLabel, subPaint, (innerW - oversW - 12f * scale).coerceAtLeast(40f)),
                    innerLeft,
                    barRect.top + 66f * scale,
                    subPaint
                )
                canvas.drawText(oversText, innerRight - oversW, barRect.top + 66f * scale, subPaint)

                val rrW = subPaint.measureText(rrText)
                canvas.drawText(
                    fitText(playersLine, subPaint, (innerW - rrW - 12f * scale).coerceAtLeast(40f)),
                    innerLeft,
                    barRect.top + 92f * scale,
                    subPaint
                )
                canvas.drawText(rrText, innerRight - rrW, barRect.top + 92f * scale, subPaint)

                if (secondaryLine.isNotBlank()) {
                    canvas.drawText(
                        fitText(secondaryLine, subPaint, innerW),
                        innerLeft,
                        barRect.top + 114f * scale,
                        subPaint
                    )
                }
            } else {
                val barH = 98f * scale
                val barRect = RectF(pad, (safeH - bottomMargin - barH).coerceAtLeast(pad), safeW - pad, safeH - bottomMargin)
                bgPaint.color = Color.argb(228, 10, 13, 20)
                canvas.drawRoundRect(barRect, radius, radius, bgPaint)
                borderPaint.color = Color.parseColor("#00E5FF")
                canvas.drawRoundRect(barRect, radius, radius, borderPaint)

                val innerW = (barRect.width() - 44f * scale).coerceAtLeast(120f)
                val leftColMaxW = innerW * 0.42f
                val leftX = barRect.left + 22f * scale
                canvas.drawText(fitText(teamLabel, accentPaint, leftColMaxW), leftX, barRect.top + 34f * scale, accentPaint)
                canvas.drawText(fitText(vsLabel, subPaint, leftColMaxW), leftX, barRect.top + 60f * scale, subPaint)
                canvas.drawText(fitText(playersLine, subPaint, leftColMaxW), leftX, barRect.top + 84f * scale, subPaint)

                val centerColMaxW = innerW * 0.28f
                val scoreX = barRect.left + 22f * scale + innerW * 0.45f
                canvas.drawText(fitText(scoreText, scorePaint, centerColMaxW), scoreX, barRect.top + 52f * scale, scorePaint)
                canvas.drawText(
                    fitText("OV ${sb.formattedOvers} • INN ${sb.innings}", subPaint, centerColMaxW),
                    scoreX,
                    barRect.top + 82f * scale,
                    subPaint
                )

                val rightColMaxW = innerW * 0.25f
                val rightX = barRect.right - 22f * scale - rightColMaxW
                canvas.drawText(fitText(rrText, titlePaint, rightColMaxW), rightX, barRect.top + 38f * scale, titlePaint)
                if (secondaryLine.isNotBlank()) {
                    canvas.drawText(
                        fitText(secondaryLine, subPaint, rightColMaxW),
                        rightX,
                        barRect.top + 68f * scale,
                        subPaint
                    )
                }
            }
        }

        // 3. Optional Bottom Commentary Ticker (independent of scoreboard visibility)
        val latestCommentary = project.commentaryLog.lastOrNull()
        if (options.includeCommentaryTicker && latestCommentary != null) {
            val tickerRect = RectF(pad, safeH - pad - tickerH, safeW - pad, safeH - pad)
            bgPaint.color = Color.argb(210, 18, 22, 32)
            canvas.drawRoundRect(tickerRect, 8f * scale, 8f * scale, bgPaint)
            val tickerText = "[OV ${latestCommentary.overNumber} • ${latestCommentary.eventType}] ${latestCommentary.commentaryText}"
            canvas.drawText(
                fitText(tickerText, subPaint, (tickerRect.width() - 28f * scale).coerceAtLeast(40f)),
                tickerRect.left + 14f * scale,
                tickerRect.top + 25f * scale,
                subPaint
            )
        }

        return bitmap
    }

    /**
     * Validates an output MP4 file strictly using [VideoAssetValidator.validateVideoFile].
     * Corrupt or zero-byte files are deleted when [autoDeleteIfCorrupt] is true.
     */
    fun validateExportedFile(
        outputFile: File,
        autoDeleteIfCorrupt: Boolean = true
    ): VideoAssetValidator.ValidationResult =
        VideoAssetValidator.validateVideoFile(outputFile, autoDeleteIfCorrupt = autoDeleteIfCorrupt)

    /**
     * Creates a unique destination file for a rendered broadcast MP4 without touching source media.
     */
    fun createOutputFile(context: Context, matchId: String): File {
        val dir = File(context.filesDir, EXPORT_DIR_NAME).apply { mkdirs() }
        val safeMatch = matchId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "match" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return File(dir, "cricket_broadcast_${safeMatch}_$stamp.mp4")
    }

    /**
     * Starts a real Media3 1.5.1 Transformer render compositing the broadcast overlay bitmap over
     * the read-only source video URI. Reports [CricketBroadcastExportState.Succeeded] ONLY after
     * post-render validation succeeds.
     */
    fun startBroadcastMp4Export(
        context: Context,
        sourceUriString: String,
        project: BroadcastProductionProject,
        options: CricketBroadcastOverlayOptions = CricketBroadcastOverlayOptions(),
        onStateChanged: (CricketBroadcastExportState) -> Unit
    ): CricketBroadcastExportHandle? {
        val appContext = context.applicationContext
        if (sourceUriString.isBlank()) {
            onStateChanged(
                CricketBroadcastExportState.Failed(
                    reason = "Source video URI is empty."
                )
            )
            return null
        }
        val parsedUri = runCatching { Uri.parse(sourceUriString) }.getOrNull()
        if (parsedUri == null || parsedUri.scheme.isNullOrBlank()) {
            onStateChanged(
                CricketBroadcastExportState.Failed(
                    reason = "Source video URI is invalid: $sourceUriString"
                )
            )
            return null
        }
        if (parsedUri.scheme == "file") {
            val filePath = parsedUri.path.orEmpty()
            val f = File(filePath)
            if (!f.exists() || f.length() <= 0L) {
                onStateChanged(
                    CricketBroadcastExportState.Failed(
                        reason = "Source video file does not exist or is empty."
                    )
                )
                return null
            }
        }

        val outputFile = createOutputFile(appContext, project.matchId)
        val (overlayW, overlayH) = probeVideoDimensions(appContext, sourceUriString)
        val overlayBitmap = try {
            renderScoreboardOverlayBitmap(project, width = overlayW, height = overlayH, options = options)
        } catch (e: Exception) {
            onStateChanged(
                CricketBroadcastExportState.Failed(
                    reason = "Failed to render broadcast overlay: ${e.localizedMessage ?: e.javaClass.simpleName}"
                )
            )
            return null
        }

        onStateChanged(
            CricketBroadcastExportState.Exporting(
                statusMessage = "Rendering MP4 with Media3 Transformer…",
                outputPath = outputFile.absolutePath
            )
        )

        val mainHandler = Handler(Looper.getMainLooper())
        val activeTransformer = AtomicReference<Transformer?>(null)
        val started = AtomicBoolean(false)
        val cancelled = AtomicBoolean(false)
        val terminalEmitted = AtomicBoolean(false)

        fun emitTerminal(state: CricketBroadcastExportState) {
            if (terminalEmitted.compareAndSet(false, true)) {
                onStateChanged(state)
            }
        }

        val startRunnable = Runnable {
            if (cancelled.get() || terminalEmitted.get()) {
                safeRecycle(overlayBitmap)
                safeDelete(outputFile)
                emitTerminal(CricketBroadcastExportState.Failed("Export cancelled.", deletedCorruptOutput = true))
                return@Runnable
            }
            try {
                val bitmapOverlay = BitmapOverlay.createStaticBitmapOverlay(overlayBitmap)
                val videoEffects: List<Effect> = if (
                    options.includeScoreboard || options.includeLowerThirdGraphic || options.includeCommentaryTicker
                ) {
                    listOf(OverlayEffect(listOf(bitmapOverlay as TextureOverlay)))
                } else {
                    emptyList()
                }

                val mediaItem = MediaItem.fromUri(Uri.parse(sourceUriString))
                val editedMediaItem = EditedMediaItem.Builder(mediaItem)
                    .setEffects(Effects(emptyList(), videoEffects))
                    .build()

                val transformer = Transformer.Builder(appContext)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            activeTransformer.set(null)
                            if (cancelled.get()) {
                                safeDelete(outputFile)
                                // Do not call overlayBitmap.recycle() after cancel race; GC reclaims safely.
                                emitTerminal(CricketBroadcastExportState.Failed("Export cancelled.", deletedCorruptOutput = true))
                                return
                            }
                            safeRecycle(overlayBitmap)
                            val validation = validateExportedFile(outputFile, autoDeleteIfCorrupt = true)
                            if (validation.isValid) {
                                emitTerminal(
                                    CricketBroadcastExportState.Succeeded(
                                        outputFile = outputFile,
                                        outputUri = Uri.fromFile(outputFile).toString(),
                                        durationMs = validation.durationMs,
                                        width = validation.width,
                                        height = validation.height,
                                        sizeBytes = outputFile.length()
                                    )
                                )
                            } else {
                                emitTerminal(
                                    CricketBroadcastExportState.Failed(
                                        reason = "Export validation failed: ${validation.errorMessage ?: "Invalid MP4 output"}",
                                        deletedCorruptOutput = true
                                    )
                                )
                            }
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            activeTransformer.set(null)
                            val deleted = safeDelete(outputFile)
                            if (!cancelled.get()) {
                                safeRecycle(overlayBitmap)
                            }
                            emitTerminal(
                                CricketBroadcastExportState.Failed(
                                    reason = if (cancelled.get()) {
                                        "Export cancelled."
                                    } else {
                                        exportException.localizedMessage
                                            ?: "Media3 Transformer error (${exportException.errorCodeName})."
                                    },
                                    deletedCorruptOutput = deleted
                                )
                            )
                        }
                    })
                    .build()

                if (cancelled.get()) {
                    safeDelete(outputFile)
                    safeRecycle(overlayBitmap)
                    emitTerminal(CricketBroadcastExportState.Failed("Export cancelled.", deletedCorruptOutput = true))
                    return@Runnable
                }
                activeTransformer.set(transformer)
                started.set(true)
                transformer.start(editedMediaItem, outputFile.absolutePath)
            } catch (e: Exception) {
                activeTransformer.set(null)
                val deleted = safeDelete(outputFile)
                if (!started.get()) {
                    safeRecycle(overlayBitmap)
                }
                emitTerminal(
                    CricketBroadcastExportState.Failed(
                        reason = "Unable to start Media3 Transformer: ${e.localizedMessage ?: e.javaClass.simpleName}",
                        deletedCorruptOutput = deleted
                    )
                )
            }
        }

        if (Looper.myLooper() == Looper.getMainLooper()) {
            startRunnable.run()
        } else {
            mainHandler.post(startRunnable)
        }

        return object : CricketBroadcastExportHandle {
            override fun cancel() {
                if (!cancelled.compareAndSet(false, true)) return
                mainHandler.post {
                    val running = activeTransformer.getAndSet(null)
                    if (running != null) {
                        runCatching { running.cancel() }
                    }
                    val deleted = safeDelete(outputFile)
                    // Never recycle overlayBitmap synchronously after transformer.start() to avoid
                    // racing with Media3's GL thread; GC reclaims it safely once released.
                    if (!started.get()) {
                        safeRecycle(overlayBitmap)
                    }
                    emitTerminal(
                        CricketBroadcastExportState.Failed(
                            reason = "Export cancelled.",
                            deletedCorruptOutput = deleted || !outputFile.exists()
                        )
                    )
                }
            }
        }
    }

    /**
     * Generates a real plain-text tactical summary report (NOT a video/PDF).
     */
    fun formatTacticalSummaryReportText(matchId: String, session: MatchTacticalSession): String =
        buildString {
            appendLine("STORYFORGE CRICKET PRO — TACTICAL SUMMARY REPORT")
            appendLine("Match ID: $matchId")
            appendLine("Session ID: ${session.sessionId}")
            appendLine("Field Positions (${session.fielders.size}):")
            session.fielders.forEach { f ->
                appendLine("  - ${f.name} (${String.format(Locale.US, "%.2f", f.xNorm)}, ${String.format(Locale.US, "%.2f", f.yNorm)})")
            }
            appendLine("Wagon Wheel Shots (${session.wagonWheelEntries.size}):")
            session.wagonWheelEntries.forEach { w ->
                appendLine("  - ${w.batterName.ifBlank { "Unknown" }}: ${w.shotType} (${w.runs} runs)")
            }
            appendLine("Pitch Map Deliveries (${session.pitchMapEntries.size}):")
            session.pitchMapEntries.forEach { p ->
                appendLine("  - ${p.bowlerName.ifBlank { "Unknown" }}: ${p.lengthCategory} / ${p.lineCategory}")
            }
            appendLine("Match Events (${session.matchEvents.size}):")
            session.matchEvents.forEach { e ->
                appendLine("  - Over ${e.overNumber} [${e.eventType}]: ${e.eventDescription}")
            }
        }

    /**
     * Writes a verified plain-text tactical summary report file under `filesDir/cricket_reports`.
     */
    fun exportTacticalTextReport(
        context: Context,
        matchId: String,
        session: MatchTacticalSession
    ): TacticalReportExportResult {
        return try {
            val dir = File(context.filesDir, REPORT_DIR_NAME).apply { mkdirs() }
            val safeMatch = matchId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifBlank { "match" }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val outFile = File(dir, "tactical_report_${safeMatch}_$stamp.txt")
            val content = formatTacticalSummaryReportText(matchId, session)
            outFile.writeText(content, Charsets.UTF_8)
            if (outFile.exists() && outFile.length() > 0L) {
                TacticalReportExportResult.Succeeded(outFile, outFile.length())
            } else {
                safeDelete(outFile)
                TacticalReportExportResult.Failed("Report file could not be verified on disk.")
            }
        } catch (e: Exception) {
            TacticalReportExportResult.Failed(e.localizedMessage ?: "Failed to write tactical summary report.")
        }
    }

    private fun safeDelete(file: File): Boolean =
        runCatching { file.exists() && file.delete() }.getOrDefault(false)

    private fun safeRecycle(bitmap: Bitmap) {
        runCatching { if (!bitmap.isRecycled) bitmap.recycle() }
    }
}
