package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageFormat
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val MT_RENDER_TAG = "RealMotionTrackRenderer"

data class MotionTrackingRenderRequest(
    val sourceUri: Uri,
    val outputFile: File,
    val trackingConfig: MotionTrackingConfig,
    val clipStartMs: Long = 0L,
    val clipEndMs: Long = -1L,
    val originalClipDurationMs: Long = -1L,
    val trackOriginMs: Long = 0L,
    val isClipAlreadyReversed: Boolean = false,
    val appliedSpeedTimeMap: SpeedTimeMap? = null,
    val pipOverlayBitmap: Bitmap? = null,
    val maxTempBytes: Long = 180L * 1024L * 1024L,
    val maxLongEdge: Int = 1920,
    val targetFps: Int = 30
)

sealed class MotionTrackingRenderResult {
    data class Success(
        val outputFile: File,
        val framesRendered: Int,
        val durationMs: Long,
        val width: Int,
        val height: Int,
        val rotationDegrees: Int,
        val audioPreserved: Boolean
    ) : MotionTrackingRenderResult()

    data class Cancelled(
        val message: String = "Tracking export cancelled. Temporary files were cleaned up."
    ) : MotionTrackingRenderResult()

    data class Failed(
        val message: String,
        val cause: Throwable? = null
    ) : MotionTrackingRenderResult()
}

/**
 * Real Android Bitmap pixel compositor for tracked attachments.
 * Applies genuine region blur, mosaic pixelation, styled text, stickers, shapes,
 * image overlays, and PiP overlays onto each video frame.
 */
object MotionTrackingCanvasCompositor {

    fun compositeAttachmentsOntoBitmap(
        frameBitmap: Bitmap,
        config: MotionTrackingConfig,
        sourceTrackTimeMs: Long,
        imageCache: Map<String, Bitmap> = emptyMap(),
        pipOverlayBitmap: Bitmap? = null
    ) {
        if (!config.isEnabled || config.attachments.isEmpty()) return
        val canvas = Canvas(frameBitmap)
        val w = frameBitmap.width
        val h = frameBitmap.height

        for (att in config.attachments) {
            if (!att.enabled) continue
            val tx = MotionTrackingMath.resolveAttachmentTransform(att, config, sourceTrackTimeMs)
            if (!tx.visible || tx.opacity <= 0.01f) continue

            val cx = tx.centerX * w
            val cy = tx.centerY * h
            val boxW = (tx.widthNorm * w).coerceAtLeast(8f)
            val boxH = (tx.heightNorm * h).coerceAtLeast(8f)
            val left = (cx - boxW * 0.5f).roundToInt().coerceIn(0, max(0, w - 2))
            val top = (cy - boxH * 0.5f).roundToInt().coerceIn(0, max(0, h - 2))
            val right = (cx + boxW * 0.5f).roundToInt().coerceIn(left + 1, w)
            val bottom = (cy + boxH * 0.5f).roundToInt().coerceIn(top + 1, h)
            val alphaInt = (tx.opacity.coerceIn(0f, 1f) * 255f).roundToInt()

            when (att.kind) {
                TrackedAttachmentKind.BLUR_REGION -> {
                    applyRegionBlur(frameBitmap, left, top, right, bottom, att.blurStrength.coerceIn(2, 32), tx.opacity)
                }
                TrackedAttachmentKind.PIXELATION_REGION -> {
                    applyRegionPixelation(frameBitmap, left, top, right, bottom, att.pixelBlockSize.coerceIn(4, 48), tx.opacity)
                }
                TrackedAttachmentKind.TEXT -> {
                    canvas.save()
                    canvas.translate(cx, cy)
                    canvas.rotate(tx.rotationDeg)
                    val textSize = (boxH * 0.42f).coerceIn(14f, 140f)
                    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = parseColorSafe(att.colorHex, Color.WHITE)
                        this.textSize = textSize
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                        alpha = alphaInt
                        setShadowLayer(4f, 0f, 2f, Color.BLACK)
                    }
                    val fm = textPaint.fontMetrics
                    val textW = textPaint.measureText(att.textContent.ifBlank { att.label })
                    val pillPadX = textSize * 0.45f
                    val pillPadY = textSize * 0.25f
                    val pillRect = RectF(
                        -textW * 0.5f - pillPadX,
                        -textSize * 0.55f - pillPadY,
                        textW * 0.5f + pillPadX,
                        textSize * 0.55f + pillPadY
                    )
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb((alphaInt * 0.55f).roundToInt(), 12, 14, 20)
                    }
                    canvas.drawRoundRect(pillRect, pillPadY, pillPadY, bgPaint)
                    val baseline = -(fm.ascent + fm.descent) * 0.5f
                    canvas.drawText(att.textContent.ifBlank { att.label }, 0f, baseline, textPaint)
                    canvas.restore()
                }
                TrackedAttachmentKind.STICKER -> {
                    canvas.save()
                    canvas.translate(cx, cy)
                    canvas.rotate(tx.rotationDeg)
                    val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        textSize = min(boxW, boxH).coerceIn(20f, 200f)
                        textAlign = Paint.Align.CENTER
                        alpha = alphaInt
                    }
                    val fm = emojiPaint.fontMetrics
                    canvas.drawText(att.stickerEmoji.ifBlank { "🎯" }, 0f, -(fm.ascent + fm.descent) * 0.5f, emojiPaint)
                    canvas.restore()
                }
                TrackedAttachmentKind.SHAPE_OVERLAY -> {
                    canvas.save()
                    canvas.translate(cx, cy)
                    canvas.rotate(tx.rotationDeg)
                    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = parseColorSafe(att.colorHex, Color.CYAN)
                        style = Paint.Style.STROKE
                        strokeWidth = max(3f, min(boxW, boxH) * 0.06f)
                        alpha = alphaInt
                    }
                    val rect = RectF(-boxW * 0.5f, -boxH * 0.5f, boxW * 0.5f, boxH * 0.5f)
                    when (att.shapeKind) {
                        TrackedShapeKind.RECTANGLE -> canvas.drawRoundRect(rect, 10f, 10f, strokePaint)
                        TrackedShapeKind.CIRCLE -> canvas.drawOval(rect, strokePaint)
                        TrackedShapeKind.CALLOUT -> {
                            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = Color.argb((alphaInt * 0.3f).roundToInt(), 0, 229, 255)
                            }
                            canvas.drawRoundRect(rect, 16f, 16f, fillPaint)
                            canvas.drawRoundRect(rect, 16f, 16f, strokePaint)
                        }
                        TrackedShapeKind.ARROW -> {
                            val path = Path().apply {
                                moveTo(-boxW * 0.45f, 0f)
                                lineTo(boxW * 0.35f, 0f)
                                lineTo(boxW * 0.12f, -boxH * 0.32f)
                                moveTo(boxW * 0.35f, 0f)
                                lineTo(boxW * 0.12f, boxH * 0.32f)
                            }
                            canvas.drawPath(path, strokePaint)
                        }
                    }
                    canvas.restore()
                }
                TrackedAttachmentKind.IMAGE_OVERLAY -> {
                    val bmp = imageCache[att.imageUri] ?: continue
                    canvas.save()
                    canvas.translate(cx, cy)
                    canvas.rotate(tx.rotationDeg)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = alphaInt }
                    val dst = RectF(-boxW * 0.5f, -boxH * 0.5f, boxW * 0.5f, boxH * 0.5f)
                    canvas.drawBitmap(bmp, null, dst, paint)
                    canvas.restore()
                }
                TrackedAttachmentKind.PIP_OVERLAY -> {
                    val bmp = imageCache[att.imageUri] ?: pipOverlayBitmap ?: continue
                    canvas.save()
                    canvas.translate(cx, cy)
                    canvas.rotate(tx.rotationDeg)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = alphaInt }
                    val dst = RectF(-boxW * 0.5f, -boxH * 0.5f, boxW * 0.5f, boxH * 0.5f)
                    canvas.drawBitmap(bmp, null, dst, paint)
                    canvas.restore()
                }
            }
        }
    }

    /**
     * Genuine separable 2-pass box blur operating directly on the tracked region pixels.
     * Deterministic across all Android API levels and avoids intermediate Bitmap allocations per frame.
     */
    fun applyRegionBlur(
        target: Bitmap,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        blurStrength: Int,
        opacity: Float
    ) {
        val rw = right - left
        val rh = bottom - top
        if (rw < 2 || rh < 2) return
        val radius = (blurStrength.coerceIn(2, 32) / 3).coerceIn(1, 10)
        val alphaMix = opacity.coerceIn(0f, 1f)
        if (alphaMix <= 0.01f) return

        val orig = IntArray(rw * rh)
        target.getPixels(orig, 0, rw, left, top, rw, rh)
        val horiz = IntArray(rw * rh)
        val out = IntArray(rw * rh)

        // Horizontal pass
        for (y in 0 until rh) {
            val rowOff = y * rw
            for (x in 0 until rw) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                var count = 0
                val xStart = max(0, x - radius)
                val xEnd = min(rw - 1, x + radius)
                for (kx in xStart..xEnd) {
                    val p = orig[rowOff + kx]
                    rSum += (p shr 16) and 0xFF
                    gSum += (p shr 8) and 0xFF
                    bSum += p and 0xFF
                    count++
                }
                val r = rSum / count
                val g = gSum / count
                val b = bSum / count
                horiz[rowOff + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }

        // Vertical pass + opacity blend
        for (y in 0 until rh) {
            val rowOff = y * rw
            val yStart = max(0, y - radius)
            val yEnd = min(rh - 1, y + radius)
            for (x in 0 until rw) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                var count = 0
                for (ky in yStart..yEnd) {
                    val p = horiz[ky * rw + x]
                    rSum += (p shr 16) and 0xFF
                    gSum += (p shr 8) and 0xFF
                    bSum += p and 0xFF
                    count++
                }
                val br = rSum / count
                val bg = gSum / count
                val bb = bSum / count
                if (alphaMix >= 0.99f) {
                    out[rowOff + x] = (0xFF shl 24) or (br shl 16) or (bg shl 8) or bb
                } else {
                    val op = orig[rowOff + x]
                    val or = (op shr 16) and 0xFF
                    val og = (op shr 8) and 0xFF
                    val ob = op and 0xFF
                    val r = (or + (br - or) * alphaMix).roundToInt().coerceIn(0, 255)
                    val g = (og + (bg - og) * alphaMix).roundToInt().coerceIn(0, 255)
                    val b = (ob + (bb - ob) * alphaMix).roundToInt().coerceIn(0, 255)
                    out[rowOff + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }
        target.setPixels(out, 0, rw, left, top, rw, rh)
    }

    /**
     * Genuine mosaic pixelation averaging each [blockSize] x [blockSize] cell directly on region pixels.
     */
    fun applyRegionPixelation(
        target: Bitmap,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        blockSize: Int,
        opacity: Float
    ) {
        val rw = right - left
        val rh = bottom - top
        if (rw < 2 || rh < 2) return
        val step = blockSize.coerceIn(4, 48)
        val alphaMix = opacity.coerceIn(0f, 1f)
        if (alphaMix <= 0.01f) return

        val pixels = IntArray(rw * rh)
        target.getPixels(pixels, 0, rw, left, top, rw, rh)

        var by = 0
        while (by < rh) {
            val yEnd = min(rh, by + step)
            var bx = 0
            while (bx < rw) {
                val xEnd = min(rw, bx + step)
                var rSum = 0
                var gSum = 0
                var bSum = 0
                var count = 0
                for (y in by until yEnd) {
                    val rowOff = y * rw
                    for (x in bx until xEnd) {
                        val p = pixels[rowOff + x]
                        rSum += (p shr 16) and 0xFF
                        gSum += (p shr 8) and 0xFF
                        bSum += p and 0xFF
                        count++
                    }
                }
                val ar = rSum / max(1, count)
                val ag = gSum / max(1, count)
                val ab = bSum / max(1, count)
                val blockColor = (0xFF shl 24) or (ar shl 16) or (ag shl 8) or ab
                for (y in by until yEnd) {
                    val rowOff = y * rw
                    for (x in bx until xEnd) {
                        if (alphaMix >= 0.99f) {
                            pixels[rowOff + x] = blockColor
                        } else {
                            val op = pixels[rowOff + x]
                            val or = (op shr 16) and 0xFF
                            val og = (op shr 8) and 0xFF
                            val ob = op and 0xFF
                            val r = (or + (ar - or) * alphaMix).roundToInt().coerceIn(0, 255)
                            val g = (og + (ag - og) * alphaMix).roundToInt().coerceIn(0, 255)
                            val b = (ob + (ab - ob) * alphaMix).roundToInt().coerceIn(0, 255)
                            pixels[rowOff + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                        }
                    }
                }
                bx += step
            }
            by += step
        }
        target.setPixels(pixels, 0, rw, left, top, rw, rh)
    }

    private fun parseColorSafe(hex: String, fallback: Int): Int =
        runCatching { Color.parseColor(hex) }.getOrDefault(fallback)
}

/**
 * Genuine Android SDK video export pass that composites tracked overlays, blur, and pixelation
 * onto every frame of an MP4 while preserving resolution, aspect ratio, rotation, and audio.
 */
object RealMotionTrackingRenderer {

    private const val CODEC_TIMEOUT_US = 10_000L

    suspend fun renderTrackedClip(
        context: Context,
        request: MotionTrackingRenderRequest,
        isCancelled: () -> Boolean = { false },
        onProgress: (percent: Int, statusMessage: String) -> Unit = { _, _ -> }
    ): MotionTrackingRenderResult = withContext(Dispatchers.IO) {
        val sessionId = UUID.randomUUID().toString().take(8)
        val tempRoot = File(context.cacheDir, "track_render_$sessionId")
        val storageGuard = ReverseTempStorageGuard(tempRoot, request.maxTempBytes)
        val tempVideoOnly = File(tempRoot, "tracked_video_only.mp4")
        val loadedImages = mutableMapOf<String, Bitmap>()

        try {
            if (isCancelled()) return@withContext MotionTrackingRenderResult.Cancelled()
            request.outputFile.parentFile?.mkdirs()
            if (request.outputFile.exists()) request.outputFile.delete()

            // Preload any attached user images safely
            for (att in request.trackingConfig.attachments) {
                if (att.enabled && att.imageUri.isNotBlank() && !loadedImages.containsKey(att.imageUri)) {
                    runCatching {
                        val uri = Uri.parse(att.imageUri)
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    }.getOrNull()?.let { bmp -> loadedImages[att.imageUri] = bmp }
                }
            }

            onProgress(3, "Inspecting source video for motion-tracked render...")
            val meta = probeVideo(context, request.sourceUri)
                ?: return@withContext MotionTrackingRenderResult.Failed("Source video could not be opened or has no video track.")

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
            val dims = ReverseVideoGeometry.computeEncoderDimensions(meta.width, meta.height, meta.rotationDegrees, request.maxLongEdge)
            val bitrateBps = ReverseVideoGeometry.estimateBitrateBps(dims.codedWidth, dims.codedHeight, request.targetFps)

            val renderRes = renderTrackedVideoOnly(
                context = context,
                sourceUri = request.sourceUri,
                outputVideoOnly = tempVideoOnly,
                clipStartUs = clipStartMs * 1000L,
                clipEndUs = clipEndMs * 1000L,
                origClipDurationMs = origClipDurMs,
                trackOriginMs = request.trackOriginMs,
                dims = dims,
                targetFps = request.targetFps,
                bitrateBps = bitrateBps,
                trackingConfig = request.trackingConfig,
                isClipAlreadyReversed = request.isClipAlreadyReversed,
                appliedSpeedTimeMap = request.appliedSpeedTimeMap,
                imageCache = loadedImages,
                pipOverlayBitmap = request.pipOverlayBitmap,
                isCancelled = isCancelled,
                onProgress = { pct ->
                    onProgress((5 + (pct * 0.80f).toInt()).coerceIn(5, 85), "Compositing tracked overlays... $pct%")
                }
            )
            if (isCancelled()) return@withContext MotionTrackingRenderResult.Cancelled()
            if (renderRes.second != null || renderRes.first == 0) {
                return@withContext MotionTrackingRenderResult.Failed(
                    renderRes.second ?: "No frames could be rendered with motion tracking."
                )
            }

            onProgress(88, "Remuxing audio with motion-tracked video...")
            val audioPreserved = remuxWithSourceAudio(
                context = context,
                sourceUri = request.sourceUri,
                videoOnlyFile = tempVideoOnly,
                outputFile = request.outputFile,
                clipStartUs = clipStartMs * 1000L,
                clipEndUs = clipEndMs * 1000L,
                orientationDegrees = dims.rotationDegrees
            )

            onProgress(95, "Validating tracked MP4 output...")
            val validation = VideoAssetValidator.validateVideoFile(request.outputFile, autoDeleteIfCorrupt = false)
            if (!validation.isValid) {
                runCatching { request.outputFile.delete() }
                return@withContext MotionTrackingRenderResult.Failed(
                    "Tracked MP4 failed validation: ${validation.errorMessage ?: "Invalid container"}"
                )
            }

            onProgress(100, "Motion-tracked render complete.")
            MotionTrackingRenderResult.Success(
                outputFile = request.outputFile,
                framesRendered = renderRes.first,
                durationMs = validation.durationMs.takeIf { it > 0L } ?: (clipEndMs - clipStartMs),
                width = dims.codedWidth,
                height = dims.codedHeight,
                rotationDegrees = dims.rotationDegrees,
                audioPreserved = audioPreserved
            )
        } catch (_: CancellationException) {
            runCatching { request.outputFile.delete() }
            MotionTrackingRenderResult.Cancelled()
        } catch (e: Exception) {
            Log.e(MT_RENDER_TAG, "renderTrackedClip failed", e)
            runCatching { request.outputFile.delete() }
            MotionTrackingRenderResult.Failed(e.localizedMessage ?: "Motion tracking export failed.", e)
        } finally {
            loadedImages.values.forEach { runCatching { it.recycle() } }
            storageGuard.cleanupAll()
        }
    }

    private data class VideoProbe(val width: Int, val height: Int, val durationMs: Long, val rotationDegrees: Int)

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

    private fun renderTrackedVideoOnly(
        context: Context,
        sourceUri: Uri,
        outputVideoOnly: File,
        clipStartUs: Long,
        clipEndUs: Long,
        origClipDurationMs: Long,
        trackOriginMs: Long,
        dims: ReverseVideoDimensions,
        targetFps: Int,
        bitrateBps: Int,
        trackingConfig: MotionTrackingConfig,
        isClipAlreadyReversed: Boolean,
        appliedSpeedTimeMap: SpeedTimeMap?,
        imageCache: Map<String, Bitmap>,
        pipOverlayBitmap: Bitmap?,
        isCancelled: () -> Boolean,
        onProgress: (Int) -> Unit
    ): Pair<Int, String?> {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var muxTrack = -1
        var framesEncoded = 0
        val reusableBitmap = Bitmap.createBitmap(dims.codedWidth, dims.codedHeight, Bitmap.Config.ARGB_8888)
        val argbPixels = IntArray(dims.codedWidth * dims.codedHeight)
        val i420Out = ByteArray((dims.codedWidth * dims.codedHeight * 3) / 2)

        try {
            extractor.setDataSource(context, sourceUri, null)
            val vTrack = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: return 0 to "No video track found."
            val inFmt = extractor.getTrackFormat(vTrack)
            val inMime = inFmt.getString(MediaFormat.KEY_MIME) ?: return 0 to "Unknown video MIME."
            extractor.selectTrack(vTrack)
            inFmt.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            decoder = MediaCodec.createDecoderByType(inMime)
            decoder.configure(inFmt, null, null, 0)
            decoder.start()

            val encFmt = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, dims.codedWidth, dims.codedHeight).apply {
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

            extractor.seekTo(clipStartUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            var inputDone = false
            var outputDone = false
            var lastOutPtsUs = -1L
            val clipSpanUs = max(1L, clipEndUs - clipStartUs)

            while (!outputDone) {
                if (isCancelled()) throw CancellationException("Cancelled during tracking render")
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
                            yuvImageToArgbBitmap(img, reusableBitmap, argbPixels)
                            img.close()

                            val localOutMs = ((decInfo.presentationTimeUs - clipStartUs) / 1000L).coerceAtLeast(0L)
                            val sourceTrackMs = TrackingTimelineMapper.mapOutputTimeToSourceTrackMs(
                                outputTimeMs = localOutMs,
                                clipStartMs = trackOriginMs,
                                clipDurationMs = origClipDurationMs,
                                isReversed = isClipAlreadyReversed,
                                speedTimeMap = appliedSpeedTimeMap
                            )
                            MotionTrackingCanvasCompositor.compositeAttachmentsOntoBitmap(
                                frameBitmap = reusableBitmap,
                                config = trackingConfig,
                                sourceTrackTimeMs = sourceTrackMs,
                                imageCache = imageCache,
                                pipOverlayBitmap = pipOverlayBitmap
                            )
                            bitmapToI420(reusableBitmap, argbPixels, i420Out)

                            val safeOutPtsUs = max(lastOutPtsUs + 1L, (decInfo.presentationTimeUs - clipStartUs).coerceAtLeast(0L))
                            lastOutPtsUs = safeOutPtsUs

                            var retries = 0
                            while (retries < 25) {
                                val encIn = encoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                                if (encIn >= 0) {
                                    val buf = encoder.getInputBuffer(encIn) ?: break
                                    buf.clear()
                                    val len = min(buf.remaining(), i420Out.size)
                                    buf.put(i420Out, 0, len)
                                    encoder.queueInputBuffer(encIn, 0, len, safeOutPtsUs, 0)
                                    framesEncoded++
                                    drainEncoder(false)
                                    break
                                }
                                drainEncoder(false)
                                retries++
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

            if (framesEncoded > 0) drainEncoder(true)
            return framesEncoded to null
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            return framesEncoded to (e.localizedMessage ?: "Tracked video render error.")
        } finally {
            runCatching { reusableBitmap.recycle() }
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun yuvImageToArgbBitmap(image: Image, dst: Bitmap, outArgb: IntArray) {
        val w = dst.width
        val h = dst.height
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
        dst.setPixels(outArgb, 0, w, 0, 0, w, h)
    }

    private fun bitmapToI420(src: Bitmap, argb: IntArray, i420: ByteArray) {
        val w = src.width
        val h = src.height
        src.getPixels(argb, 0, w, 0, 0, w, h)
        val ySize = w * h
        val uBase = ySize
        val vBase = ySize + (w / 2) * (h / 2)
        var yIdx = 0
        var uIdx = uBase
        var vIdx = vBase
        for (y in 0 until h) {
            val rowOff = y * w
            for (x in 0 until w) {
                val p = argb[rowOff + x]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                val Y = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255)
                i420[yIdx++] = Y.toByte()
                if ((y and 1) == 0 && (x and 1) == 0) {
                    val U = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val V = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    i420[uIdx++] = U.toByte()
                    i420[vIdx++] = V.toByte()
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
            Log.w(MT_RENDER_TAG, "remuxWithSourceAudio warning: ${e.message}")
            return false
        } finally {
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { vEx.release() }
            runCatching { aEx.release() }
        }
    }
}
