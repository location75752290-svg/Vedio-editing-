package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.util.Log
import android.view.Surface
import androidx.annotation.OptIn
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.TextureOverlay
import com.example.domain.model.ClipEffectsConfig
import com.example.domain.model.ClipTransitionConfig
import com.example.domain.model.ProjectCutItem
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// =============================================================================
// 1. REAL CLIP BOUNDARY FADE SHADER (Fade In / Fade Out)
// =============================================================================

@OptIn(UnstableApi::class)
class ClipBoundaryFadeGlEffect(
    val fadeInDurationMs: Long = 0L,
    val fadeOutDurationMs: Long = 0L,
    val clipDurationMs: Long = 0L
) : GlEffect {

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return fadeInDurationMs <= 0L && fadeOutDurationMs <= 0L
    }

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return ClipBoundaryFadeShaderProgram(
            fadeInUs = (fadeInDurationMs * 1000L).coerceAtLeast(0L),
            fadeOutUs = (fadeOutDurationMs * 1000L).coerceAtLeast(0L),
            clipDurationUs = (clipDurationMs * 1000L).coerceAtLeast(1L),
            useHdr = useHdr
        )
    }
}

@OptIn(UnstableApi::class)
private class ClipBoundaryFadeShaderProgram(
    private val fadeInUs: Long,
    private val fadeOutUs: Long,
    private val clipDurationUs: Long,
    useHdr: Boolean
) : BaseGlShaderProgram(useHdr, 1) {

    private var program: GlProgram? = null

    init {
        try {
            val p = GlProgram(
                SerpColorGradingGlEffect.VERTEX_SHADER,
                """
                precision highp float;
                uniform sampler2D uTexSampler;
                uniform float uFadeFactor;
                varying vec2 vTexSamplingCoord;
                void main() {
                    vec4 c = texture2D(uTexSampler, vTexSamplingCoord);
                    gl_FragColor = vec4(c.rgb * uFadeFactor, c.a);
                }
                """.trimIndent()
            )
            p.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            program = p
        } catch (e: Exception) {
            release()
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size =
        Size(inputWidth.coerceAtLeast(1), inputHeight.coerceAtLeast(1))

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val p = program ?: throw VideoFrameProcessingException("BoundaryFade program not initialized")
        var factor = 1f
        if (fadeInUs > 0L && presentationTimeUs < fadeInUs) {
            val raw = (presentationTimeUs.toFloat() / fadeInUs.toFloat()).coerceIn(0f, 1f)
            factor = min(factor, Stage6TransitionEngine.smoothstep(raw))
        }
        if (fadeOutUs > 0L && clipDurationUs > 0L) {
            val rem = (clipDurationUs - presentationTimeUs).coerceAtLeast(0L)
            if (rem < fadeOutUs) {
                val raw = (rem.toFloat() / fadeOutUs.toFloat()).coerceIn(0f, 1f)
                factor = min(factor, Stage6TransitionEngine.smoothstep(raw))
            }
        }
        try {
            p.use()
            p.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            p.setFloatUniform("uFadeFactor", factor.coerceIn(0f, 1f))
            p.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        runCatching { program?.delete() }
        program = null
        super.release()
    }
}

// =============================================================================
// 2. SHARED HARDWARE/FALLBACK SECONDARY VIDEO FRAME DECODER ON GL THREAD
// =============================================================================

/**
 * Decodes real sequential video frames from a local or content URI into a GL_TEXTURE_2D
 * texture (via MediaExtractor + MediaCodec -> SurfaceTexture -> OES-to-2D FBO shader, with
 * deterministic MediaMetadataRetriever fallback if hardware decoder allocation fails).
 * Must ONLY be invoked on Media3's single GL thread.
 */
internal class GlSecondaryVideoFrameSource(
    private val context: Context,
    private val mediaUri: String,
    private val cropMode: String = "Fit"
) {
    private var oesTexId: Int = 0
    private var fboTexId: Int = 0
    private var fboId: Int = 0
    private var fboWidth: Int = 0
    private var fboHeight: Int = 0
    private var oesProgram: GlProgram? = null
    private var fallbackTexId: Int = 0

    private var surfaceTexture: SurfaceTexture? = null
    private var surface: Surface? = null
    private var extractor: MediaExtractor? = null
    private var codec: MediaCodec? = null
    private var codecConfigured: Boolean = false
    private var codecFailed: Boolean = false
    private var sawInputEos: Boolean = false
    private var lastDecodedPtsUs: Long = Long.MIN_VALUE
    private var lastRequestedSourceMs: Long = Long.MIN_VALUE

    private var videoWidth: Int = 2
    private var videoHeight: Int = 2
    private val texMatrix = FloatArray(16)
    private val frameAvailableLock = Object()
    @Volatile
    private var framePending = false
    private val retriever: MediaMetadataRetriever by lazy {
        MediaMetadataRetriever().apply {
            runCatching { setDataSource(context, Uri.parse(mediaUri)) }
        }
    }
    private var retrieverInitialized = false
    private var decoderErrorCount = 0

    fun getVideoSize(): Size = Size(videoWidth.coerceAtLeast(2), videoHeight.coerceAtLeast(2))

    @OptIn(UnstableApi::class)
    fun obtainFrameTextureId(sourceTimeMs: Long, fallbackTex: Int): Int {
        if (mediaUri.isBlank()) return fallbackTex
        val safeSourceUs = (sourceTimeMs.coerceAtLeast(0L) * 1000L)

        // Reuse existing texture if same source frame window (< 16ms) was just decoded
        if (abs(sourceTimeMs - lastRequestedSourceMs) < 16L) {
            if (fboTexId != 0 && !codecFailed) return fboTexId
            if (fallbackTexId != 0 && codecFailed) return fallbackTexId
        }
        lastRequestedSourceMs = sourceTimeMs

        if (!codecConfigured && !codecFailed) {
            initHardwareDecoder()
        }

        if (codecConfigured && !codecFailed) {
            val renderedToFbo = decodeHardwareFrameAt(safeSourceUs)
            if (renderedToFbo && fboTexId != 0) {
                return fboTexId
            }
        }

        // Deterministic MediaMetadataRetriever frame extraction fallback (zero synthetic frames!)
        val bmp = extractRetrieverFrame(safeSourceUs) ?: return if (fallbackTexId != 0) fallbackTexId else fallbackTex
        return uploadBitmapToTexture2D(bmp)
    }

    private fun initHardwareDecoder() {
        try {
            val ext = MediaExtractor()
            ext.setDataSource(context, Uri.parse(mediaUri), null)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until ext.trackCount) {
                val f = ext.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("video/")) {
                    trackIndex = i
                    format = f
                    break
                }
            }
            if (trackIndex < 0 || format == null) {
                ext.release()
                codecFailed = true
                return
            }
            ext.selectTrack(trackIndex)
            videoWidth = format.getInteger(MediaFormat.KEY_WIDTH).coerceAtLeast(2)
            videoHeight = format.getInteger(MediaFormat.KEY_HEIGHT).coerceAtLeast(2)

            val texIds = IntArray(1)
            GLES20.glGenTextures(1, texIds, 0)
            oesTexId = texIds[0]
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            val st = SurfaceTexture(oesTexId).apply {
                setDefaultBufferSize(videoWidth, videoHeight)
                setOnFrameAvailableListener {
                    synchronized(frameAvailableLock) {
                        framePending = true
                        frameAvailableLock.notifyAll()
                    }
                }
            }
            val surf = Surface(st)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: "video/avc"
            val dec = MediaCodec.createDecoderByType(mime)
            dec.configure(format, surf, null, 0)
            dec.start()

            extractor = ext
            codec = dec
            surfaceTexture = st
            surface = surf
            codecConfigured = true
        } catch (e: Exception) {
            Log.w("GlSecondaryVideo", "Hardware decoder unavailable, falling back to MediaMetadataRetriever: ${e.message}")
            releaseCodecResourcesOnly()
            codecFailed = true
        }
    }

    @OptIn(UnstableApi::class)
    private fun decodeHardwareFrameAt(targetPtsUs: Long): Boolean {
        val ext = extractor ?: return false
        val dec = codec ?: return false
        val st = surfaceTexture ?: return false
        return try {
            // Seek if jumping backwards or significantly forward (> 1.5s)
            if (lastDecodedPtsUs == Long.MIN_VALUE || targetPtsUs < lastDecodedPtsUs - 50_000L || targetPtsUs - lastDecodedPtsUs > 1_500_000L) {
                dec.flush()
                ext.seekTo(targetPtsUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                sawInputEos = false
                lastDecodedPtsUs = Long.MIN_VALUE
            }

            val info = MediaCodec.BufferInfo()
            var loops = 0
            var gotFrame = false
            while (loops < 90 && !gotFrame) {
                loops++
                if (!sawInputEos) {
                    val inIdx = dec.dequeueInputBuffer(4000)
                    if (inIdx >= 0) {
                        val buf = dec.getInputBuffer(inIdx)
                        if (buf != null) {
                            val size = ext.readSampleData(buf, 0)
                            if (size < 0) {
                                dec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEos = true
                            } else {
                                val pts = ext.sampleTime
                                dec.queueInputBuffer(inIdx, 0, size, pts, 0)
                                ext.advance()
                            }
                        }
                    }
                }

                val outIdx = dec.dequeueOutputBuffer(info, 4000)
                if (outIdx >= 0) {
                    val shouldRender = info.size > 0 && (info.presentationTimeUs >= targetPtsUs - 20_000L || (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0)
                    lastDecodedPtsUs = info.presentationTimeUs
                    dec.releaseOutputBuffer(outIdx, shouldRender)
                    if (shouldRender) {
                        synchronized(frameAvailableLock) {
                            val deadline = System.currentTimeMillis() + 80L
                            while (!framePending && System.currentTimeMillis() < deadline) {
                                frameAvailableLock.wait(25L)
                            }
                            framePending = false
                        }
                        st.updateTexImage()
                        st.getTransformMatrix(texMatrix)
                        renderOesToFbo()
                        gotFrame = true
                    }
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        break
                    }
                } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val nf = dec.outputFormat
                    videoWidth = nf.getInteger(MediaFormat.KEY_WIDTH).coerceAtLeast(2)
                    videoHeight = nf.getInteger(MediaFormat.KEY_HEIGHT).coerceAtLeast(2)
                }
            }
            gotFrame
        } catch (e: Exception) {
            decoderErrorCount++
            Log.w("GlSecondaryVideo", "Frame decode fallback triggered: ${e.message}")
            if (decoderErrorCount >= 3) {
                releaseCodecResourcesOnly()
                codecFailed = true
            }
            false
        }
    }

    @OptIn(UnstableApi::class)
    private fun renderOesToFbo() {
        val (targetW, targetH) = computeCropDimensions(videoWidth, videoHeight, cropMode)
        if (fboId == 0 || fboWidth != targetW || fboHeight != targetH) {
            allocateFbo(targetW, targetH)
        }
        if (oesProgram == null) {
            oesProgram = GlProgram(
                """
                attribute vec4 aFramePosition;
                uniform mat4 uTexMatrix;
                varying vec2 vTexCoord;
                varying vec2 vNormCoord;
                void main() {
                    gl_Position = aFramePosition;
                    vec2 uv = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
                    vNormCoord = uv;
                    vec4 transformed = uTexMatrix * vec4(uv, 0.0, 1.0);
                    vTexCoord = transformed.xy;
                }
                """.trimIndent(),
                """
                #extension GL_OES_EGL_image_external : require
                precision highp float;
                uniform samplerExternalOES uExtSampler;
                uniform vec4 uCropBounds; // left, bottom, width, height
                uniform float uCircleMask;
                varying vec2 vTexCoord;
                varying vec2 vNormCoord;
                void main() {
                    vec2 mapped = vec2(
                        uCropBounds.x + vTexCoord.x * uCropBounds.z,
                        uCropBounds.y + vTexCoord.y * uCropBounds.w
                    );
                    vec4 c = texture2D(uExtSampler, mapped);
                    if (uCircleMask > 0.5) {
                        float d = distance(vNormCoord, vec2(0.5, 0.5));
                        if (d > 0.495) {
                            c = vec4(0.0, 0.0, 0.0, 0.0);
                        }
                    }
                    gl_FragColor = c;
                }
                """.trimIndent()
            ).apply {
                setBufferAttribute(
                    "aFramePosition",
                    GlUtil.getNormalizedCoordinateBounds(),
                    GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
                )
            }
        }

        val prevFbo = IntArray(1)
        val prevViewport = IntArray(4)
        GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, prevFbo, 0)
        GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, prevViewport, 0)

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboId)
        GLES20.glViewport(0, 0, fboWidth, fboHeight)
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        val p = oesProgram!!
        p.use()
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
        p.setSamplerTexIdUniform("uExtSampler", oesTexId, 0)
        p.setFloatsUniform("uTexMatrix", texMatrix)
        val cropBounds = computeNormalizedCropBounds(videoWidth, videoHeight, cropMode)
        p.setFloatsUniform("uCropBounds", cropBounds)
        p.setFloatUniform("uCircleMask", if (cropMode == "Circle") 1f else 0f)
        p.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, prevFbo[0])
        GLES20.glViewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3])
    }

    private fun allocateFbo(w: Int, h: Int) {
        if (fboTexId != 0) GLES20.glDeleteTextures(1, intArrayOf(fboTexId), 0)
        if (fboId != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(fboId), 0)

        val textures = IntArray(1)
        val fbos = IntArray(1)
        GLES20.glGenTextures(1, textures, 0)
        GLES20.glGenFramebuffers(1, fbos, 0)
        fboTexId = textures[0]
        fboId = fbos[0]
        fboWidth = w
        fboHeight = h

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTexId)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        val prevFbo = IntArray(1)
        GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, prevFbo, 0)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fboId)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, fboTexId, 0)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, prevFbo[0])
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }

    private fun extractRetrieverFrame(sourceUs: Long): Bitmap? {
        return try {
            if (!retrieverInitialized) {
                retriever.setDataSource(context, Uri.parse(mediaUri))
                retrieverInitialized = true
            }
            val raw = retriever.getFrameAtTime(sourceUs, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: retriever.getFrameAtTime(sourceUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
            videoWidth = raw.width.coerceAtLeast(2)
            videoHeight = raw.height.coerceAtLeast(2)
            val cropped = applyBitmapCropMode(raw, cropMode)
            if (cropped !== raw) raw.recycle()
            cropped
        } catch (_: Exception) {
            null
        }
    }

    private fun uploadBitmapToTexture2D(bitmap: Bitmap): Int {
        if (fallbackTexId == 0) {
            val t = IntArray(1)
            GLES20.glGenTextures(1, t, 0)
            fallbackTexId = t[0]
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fallbackTexId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        videoWidth = bitmap.width.coerceAtLeast(2)
        videoHeight = bitmap.height.coerceAtLeast(2)
        bitmap.recycle()
        return fallbackTexId
    }

    private fun releaseCodecResourcesOnly() {
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        runCatching { extractor?.release() }
        runCatching { surface?.release() }
        runCatching { surfaceTexture?.release() }
        codec = null
        extractor = null
        surface = null
        surfaceTexture = null
    }

    @OptIn(UnstableApi::class)
    fun release() {
        releaseCodecResourcesOnly()
        runCatching { oesProgram?.delete() }
        oesProgram = null
        if (oesTexId != 0) runCatching { GLES20.glDeleteTextures(1, intArrayOf(oesTexId), 0) }
        if (fboTexId != 0) runCatching { GLES20.glDeleteTextures(1, intArrayOf(fboTexId), 0) }
        if (fallbackTexId != 0) runCatching { GLES20.glDeleteTextures(1, intArrayOf(fallbackTexId), 0) }
        if (fboId != 0) runCatching { GLES20.glDeleteFramebuffers(1, intArrayOf(fboId), 0) }
        oesTexId = 0
        fboTexId = 0
        fallbackTexId = 0
        fboId = 0
        if (retrieverInitialized) {
            runCatching { retriever.release() }
            retrieverInitialized = false
        }
    }

    companion object {
        fun computeCropDimensions(srcW: Int, srcH: Int, cropMode: String): Pair<Int, Int> {
            val w = srcW.coerceAtLeast(2)
            val h = srcH.coerceAtLeast(2)
            val targetAspect = when (cropMode) {
                "16:9" -> 16f / 9f
                "1:1", "Circle" -> 1f
                else -> return w to h
            }
            val currentAspect = w.toFloat() / h.toFloat()
            return if (currentAspect > targetAspect) {
                ((h * targetAspect).toInt().coerceAtLeast(2)) to h
            } else {
                w to ((w / targetAspect).toInt().coerceAtLeast(2))
            }
        }

        fun computeNormalizedCropBounds(srcW: Int, srcH: Int, cropMode: String): FloatArray {
            val targetAspect = when (cropMode) {
                "16:9" -> 16f / 9f
                "1:1", "Circle" -> 1f
                "Fill" -> 9f / 16f
                else -> return floatArrayOf(0f, 0f, 1f, 1f)
            }
            val currentAspect = srcW.coerceAtLeast(1).toFloat() / srcH.coerceAtLeast(1).toFloat()
            return if (currentAspect > targetAspect) {
                val normW = (targetAspect / currentAspect).coerceIn(0.1f, 1f)
                floatArrayOf((1f - normW) / 2f, 0f, normW, 1f)
            } else {
                val normH = (currentAspect / targetAspect).coerceIn(0.1f, 1f)
                floatArrayOf(0f, (1f - normH) / 2f, 1f, normH)
            }
        }

        fun applyBitmapCropMode(src: Bitmap, cropMode: String): Bitmap {
            val w = src.width.coerceAtLeast(2)
            val h = src.height.coerceAtLeast(2)
            val targetAspect = when (cropMode) {
                "16:9" -> 16f / 9f
                "1:1", "Circle" -> 1f
                else -> return src
            }
            val curAspect = w.toFloat() / h.toFloat()
            val (cropW, cropH) = if (curAspect > targetAspect) {
                (h * targetAspect).toInt().coerceAtLeast(2) to h
            } else {
                w to (w / targetAspect).toInt().coerceAtLeast(2)
            }
            val left = ((w - cropW) / 2).coerceAtLeast(0)
            val top = ((h - cropH) / 2).coerceAtLeast(0)
            val cropped = Bitmap.createBitmap(src, left, top, cropW, cropH)
            if (cropMode != "Circle") return cropped

            val size = min(cropped.width, cropped.height)
            val circleOut = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(circleOut)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val path = Path().apply {
                addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW)
            }
            c.clipPath(path)
            c.drawBitmap(cropped, 0f, 0f, paint)
            if (cropped !== src) cropped.recycle()
            return circleOut
        }
    }
}

// =============================================================================
// 3. REAL DUAL-CLIP INTER-CLIP TRANSITION GLSL SHADER EFFECT
// =============================================================================

@OptIn(UnstableApi::class)
class DualClipTransitionGlEffect(
    val incomingUri: String,
    val incomingSourceStartMs: Long,
    val overlapDurationMs: Long,
    val transitionType: String,
    val direction: String = "Left",
    val incomingColorMatrix4x4: FloatArray? = null
) : GlEffect {

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return incomingUri.isBlank() || overlapDurationMs <= 0L || transitionType == ClipTransitionConfig.TYPE_NONE
    }

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return DualClipTransitionShaderProgram(
            context = context,
            incomingUri = incomingUri,
            incomingSourceStartMs = incomingSourceStartMs,
            overlapDurationMs = overlapDurationMs,
            transitionType = transitionType,
            direction = direction,
            incomingColorMatrix4x4 = incomingColorMatrix4x4,
            useHdr = useHdr
        )
    }
}

@OptIn(UnstableApi::class)
private class DualClipTransitionShaderProgram(
    private val context: Context,
    private val incomingUri: String,
    private val incomingSourceStartMs: Long,
    private val overlapDurationMs: Long,
    private val transitionType: String,
    private val direction: String,
    private val incomingColorMatrix4x4: FloatArray?,
    useHdr: Boolean
) : BaseGlShaderProgram(useHdr, 1) {

    private var program: GlProgram? = null
    private var incomingSource: GlSecondaryVideoFrameSource? = null
    private val hasIncomingMatrix = incomingColorMatrix4x4 != null && incomingColorMatrix4x4.size == 16
    private val matrix4x4 = incomingColorMatrix4x4 ?: FloatArray(16).apply {
        this[0] = 1f; this[5] = 1f; this[10] = 1f; this[15] = 1f
    }

    private val modeCode: Float = when (transitionType) {
        ClipTransitionConfig.TYPE_WIPE_LEFT -> 1f
        ClipTransitionConfig.TYPE_WIPE_RIGHT -> 2f
        ClipTransitionConfig.TYPE_WIPE_UP -> 3f
        ClipTransitionConfig.TYPE_WIPE_DOWN -> 4f
        ClipTransitionConfig.TYPE_SLIDE_LEFT -> 5f
        ClipTransitionConfig.TYPE_SLIDE_RIGHT -> 6f
        ClipTransitionConfig.TYPE_ZOOM -> if (direction.equals("Out", true)) 8f else 7f
        else -> 0f // Cross Dissolve
    }

    init {
        try {
            val p = GlProgram(SerpColorGradingGlEffect.VERTEX_SHADER, FRAGMENT_SHADER)
            p.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
            program = p
            incomingSource = GlSecondaryVideoFrameSource(context, incomingUri)
        } catch (e: Exception) {
            release()
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size =
        Size(inputWidth.coerceAtLeast(1), inputHeight.coerceAtLeast(1))

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val p = program ?: throw VideoFrameProcessingException("Transition shader program not initialized")
        val rawProgress = ((presentationTimeUs / 1000f) / overlapDurationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
        val eased = Stage6TransitionEngine.smoothstep(rawProgress)
        val targetSrcMs = incomingSourceStartMs + (presentationTimeUs / 1000L).coerceIn(0L, overlapDurationMs)
        val incomingTexId = incomingSource?.obtainFrameTextureId(targetSrcMs, inputTexId) ?: inputTexId

        try {
            p.use()
            p.setSamplerTexIdUniform("uTexA", inputTexId, 0)
            p.setSamplerTexIdUniform("uTexB", incomingTexId, 1)
            p.setFloatUniform("uProgress", eased)
            p.setFloatUniform("uMode", modeCode)
            p.setFloatUniform("uHasMatB", if (hasIncomingMatrix) 1f else 0f)
            p.setFloatsUniform("uMatB", matrix4x4)
            p.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        runCatching { incomingSource?.release() }
        incomingSource = null
        runCatching { program?.delete() }
        program = null
        super.release()
    }

    companion object {
        private const val FRAGMENT_SHADER = """
            precision highp float;
            uniform sampler2D uTexA;
            uniform sampler2D uTexB;
            uniform float uProgress;
            uniform float uMode;
            uniform float uHasMatB;
            uniform mat4 uMatB;
            varying vec2 vTexSamplingCoord;

            vec4 sampleB(vec2 uv) {
                vec2 clamped = clamp(uv, 0.0, 1.0);
                vec4 b = texture2D(uTexB, clamped);
                if (uHasMatB > 0.5) {
                    vec4 transformed = uMatB * vec4(b.rgb, 1.0);
                    b.rgb = clamp(transformed.rgb, 0.0, 1.0);
                }
                return b;
            }

            void main() {
                vec2 uv = vTexSamplingCoord;
                float t = clamp(uProgress, 0.0, 1.0);
                int mode = int(uMode + 0.5);

                if (mode == 1) {
                    // Wipe Left: new clip reveals from right edge moving left
                    float edge = 1.0 - t;
                    float m = smoothstep(edge - 0.02, edge + 0.02, uv.x);
                    gl_FragColor = mix(texture2D(uTexA, uv), sampleB(uv), m);
                } else if (mode == 2) {
                    // Wipe Right: new clip reveals from left edge moving right
                    float m = 1.0 - smoothstep(t - 0.02, t + 0.02, uv.x);
                    gl_FragColor = mix(texture2D(uTexA, uv), sampleB(uv), m);
                } else if (mode == 3) {
                    // Wipe Up: GL v=0 is bottom, reveals upward from 0..t
                    float m = 1.0 - smoothstep(t - 0.02, t + 0.02, uv.y);
                    gl_FragColor = mix(texture2D(uTexA, uv), sampleB(uv), m);
                } else if (mode == 4) {
                    // Wipe Down: reveals downward from top (1-t..1)
                    float edge = 1.0 - t;
                    float m = smoothstep(edge - 0.02, edge + 0.02, uv.y);
                    gl_FragColor = mix(texture2D(uTexA, uv), sampleB(uv), m);
                } else if (mode == 5) {
                    // Slide Left: A exits left, B enters from right
                    float boundary = 1.0 - t;
                    if (uv.x < boundary) {
                        gl_FragColor = texture2D(uTexA, vec2(uv.x + t, uv.y));
                    } else {
                        gl_FragColor = sampleB(vec2(uv.x - boundary, uv.y));
                    }
                } else if (mode == 6) {
                    // Slide Right: A exits right, B enters from left
                    if (uv.x < t) {
                        gl_FragColor = sampleB(vec2(uv.x + (1.0 - t), uv.y));
                    } else {
                        gl_FragColor = texture2D(uTexA, vec2(uv.x - t, uv.y));
                    }
                } else if (mode == 7 || mode == 8) {
                    // Zoom In (7) or Zoom Out (8)
                    float scaleA = (mode == 8) ? (1.0 - 0.35 * t) : (1.0 + 0.45 * t);
                    float scaleB = (mode == 8) ? (1.35 - 0.35 * t) : (0.72 + 0.28 * t);
                    vec2 uvA = (uv - 0.5) / max(scaleA, 0.25) + 0.5;
                    vec2 uvB = (uv - 0.5) / max(scaleB, 0.25) + 0.5;
                    vec4 colA = texture2D(uTexA, clamp(uvA, 0.0, 1.0));
                    vec4 colB = sampleB(uvB);
                    gl_FragColor = mix(colA, colB, t);
                } else {
                    // 0 = Cross Dissolve
                    gl_FragColor = mix(texture2D(uTexA, uv), sampleB(uv), t);
                }
            }
        """
    }
}

// =============================================================================
// 4. REAL VIDEO & IMAGE PiP TEXTURE OVERLAY FOR MEDIA3 OVERLAY EFFECT
// =============================================================================

@OptIn(UnstableApi::class)
class VideoPipTextureOverlay(
    private val context: Context,
    private val clip: TimelineOverlayClip,
    private val itemTimelineOffsetMs: Long
) : TextureOverlay() {

    private var videoSource: GlSecondaryVideoFrameSource? = null
    private var emptyTexId: Int = 0
    private var imageTexId: Int = 0
    private var imageSize: Size = Size(2, 2)
    private var imageLoadAttempted = false

    override fun configure(videoSize: Size) {
        super.configure(videoSize)
        ensureEmptyTexture()
        if (clip.isVideo) {
            if (videoSource == null) {
                videoSource = GlSecondaryVideoFrameSource(context, clip.uri, clip.cropMode)
            }
        } else if (!imageLoadAttempted) {
            loadStaticImageTexture()
        }
    }

    private fun ensureEmptyTexture() {
        if (emptyTexId != 0) return
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        emptyTexId = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, emptyTexId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        val transparentPixel = ByteBuffer.allocateDirect(4).apply {
            put(byteArrayOf(0, 0, 0, 0))
            position(0)
        }
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 1, 1, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, transparentPixel)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }

    private fun loadStaticImageTexture() {
        imageLoadAttempted = true
        runCatching {
            val bmp = context.contentResolver.openInputStream(Uri.parse(clip.uri))?.use {
                BitmapFactory.decodeStream(it)
            } ?: return
            val cropped = GlSecondaryVideoFrameSource.applyBitmapCropMode(bmp, clip.cropMode)
            if (cropped !== bmp) bmp.recycle()
            val ids = IntArray(1)
            GLES20.glGenTextures(1, ids, 0)
            imageTexId = ids[0]
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, imageTexId)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, cropped, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
            imageSize = Size(cropped.width.coerceAtLeast(2), cropped.height.coerceAtLeast(2))
            cropped.recycle()
        }
    }

    override fun getTextureId(presentationTimeUs: Long): Int {
        ensureEmptyTexture()
        val globalTimelineMs = itemTimelineOffsetMs + (presentationTimeUs / 1000L)
        if (!clip.isEnabled || globalTimelineMs !in clip.timelineStartMs..clip.endMs) {
            return emptyTexId
        }
        return if (clip.isVideo) {
            val sourceTimeMs = clip.sourceStartMs + (globalTimelineMs - clip.timelineStartMs).coerceAtLeast(0L)
            val src = videoSource ?: GlSecondaryVideoFrameSource(context, clip.uri, clip.cropMode).also { videoSource = it }
            src.obtainFrameTextureId(sourceTimeMs, emptyTexId)
        } else {
            if (!imageLoadAttempted) loadStaticImageTexture()
            if (imageTexId != 0) imageTexId else emptyTexId
        }
    }

    override fun getTextureSize(presentationTimeUs: Long): Size {
        val globalTimelineMs = itemTimelineOffsetMs + (presentationTimeUs / 1000L)
        if (!clip.isEnabled || globalTimelineMs !in clip.timelineStartMs..clip.endMs) {
            return Size(1, 1)
        }
        return if (clip.isVideo) {
            videoSource?.getVideoSize() ?: Size(2, 2)
        } else {
            imageSize
        }
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val globalTimelineMs = itemTimelineOffsetMs + (presentationTimeUs / 1000L)
        val spec = Stage6PipEngine.computeOverlaySettingsAtMs(clip, globalTimelineMs)
        return OverlaySettings.Builder()
            .setBackgroundFrameAnchor(spec.ndcAnchorX, spec.ndcAnchorY)
            .setScale(spec.scale, spec.scale)
            .setRotationDegrees(-spec.rotationDegrees)
            .setAlphaScale(spec.alpha)
            .build()
    }

    override fun release() {
        runCatching { videoSource?.release() }
        videoSource = null
        if (emptyTexId != 0) runCatching { GLES20.glDeleteTextures(1, intArrayOf(emptyTexId), 0) }
        if (imageTexId != 0) runCatching { GLES20.glDeleteTextures(1, intArrayOf(imageTexId), 0) }
        emptyTexId = 0
        imageTexId = 0
        super.release()
    }
}

// =============================================================================
// 5. STAGE 6 EXPORT PLAN BUILDER (TESTABLE WITHOUT GL / EMULATOR)
// =============================================================================

data class Stage6ExportVideoChunk(
    val segmentIndex: Int,
    val segment: ProjectCutItem,
    val sourceStartMs: Long,
    val sourceEndMs: Long,
    val timelineOffsetMs: Long,
    val fadeInDurationMs: Long = 0L,
    val fadeOutDurationMs: Long = 0L,
    val interClipJunction: V1TransitionJunction? = null
) {
    val durationMs: Long get() = (sourceEndMs - sourceStartMs).coerceAtLeast(0L)
}

data class Stage6ExportPlan(
    val v1Layout: V1TimelineLayout,
    val videoChunks: List<Stage6ExportVideoChunk>,
    val incomingTransitionAudioPlacements: List<ExportAudioPlacement>,
    val outgoingJunctionFadeOutMsBySegmentIndex: Map<Int, Long>,
    val totalDurationMs: Long
)

object Stage6ExportPlanBuilder {

    /**
     * Decomposes multi-clip V1 segments (plus active junction transitions & boundary fades) into
     * exact Media3 chunk descriptors and incoming transition A1 audio crossfade placements.
     * Supports arbitrary segment reorder, per-clip effects/grading isolation, and A/V sync.
     */
    fun buildPlan(
        segments: List<ProjectCutItem>,
        sourceVideoUri: String,
        a1Audible: Boolean,
        a1GainPercent: Float,
        a1PanBalance: Float
    ): Stage6ExportPlan {
        val layout = Stage6TransitionEngine.computeV1TimelineLayout(segments)
        val chunks = mutableListOf<Stage6ExportVideoChunk>()
        val junctionAudioPlacements = mutableListOf<ExportAudioPlacement>()
        val junctionMap = layout.junctions.associateBy { it.junctionIndex }

        for (item in layout.items) {
            val seg = item.segment
            val bodyDur = item.bodyDurationMs
            val hasFadeIn = seg.incomingTransition?.isActive() == true &&
                seg.incomingTransition.type == ClipTransitionConfig.TYPE_FADE_IN
            val hasFadeOut = seg.transitionToNext?.isActive() == true &&
                seg.transitionToNext.type == ClipTransitionConfig.TYPE_FADE_OUT

            if (bodyDur > 0L) {
                val bodyTimelineOffset = item.timelineStartMs + item.incomingOverlapMs
                chunks.add(
                    Stage6ExportVideoChunk(
                        segmentIndex = item.index,
                        segment = seg,
                        sourceStartMs = item.bodySourceStartMs,
                        sourceEndMs = item.bodySourceEndMs,
                        timelineOffsetMs = bodyTimelineOffset,
                        fadeInDurationMs = if (hasFadeIn && item.incomingOverlapMs == 0L) {
                            seg.incomingTransition!!.durationMs.coerceAtMost(bodyDur)
                        } else 0L,
                        fadeOutDurationMs = if (hasFadeOut && item.outgoingOverlapMs == 0L) {
                            seg.transitionToNext!!.durationMs.coerceAtMost(bodyDur)
                        } else 0L,
                        interClipJunction = null
                    )
                )
            }

            val junction = junctionMap[item.index]
            if (junction != null && junction.overlapMs > 0L) {
                chunks.add(
                    Stage6ExportVideoChunk(
                        segmentIndex = item.index,
                        segment = seg,
                        sourceStartMs = (seg.endMs - junction.overlapMs).coerceAtLeast(seg.startMs),
                        sourceEndMs = seg.endMs,
                        timelineOffsetMs = junction.timelineStartMs,
                        fadeInDurationMs = 0L,
                        fadeOutDurationMs = 0L,
                        interClipJunction = junction
                    )
                )

                // Queue incoming Clip B's A1 audio crossfade head aligned identically with junction start
                if (a1Audible && a1GainPercent > 0.1f && sourceVideoUri.isNotBlank()) {
                    val inc = junction.incomingSegment
                    junctionAudioPlacements.add(
                        ExportAudioPlacement(
                            trackType = AudioTrackType.ORIGINAL_VIDEO,
                            clip = AudioClipItem(
                                id = "trans_a1_in_${item.index}",
                                title = "Transition In A1",
                                uri = sourceVideoUri,
                                sourceStartMs = inc.startMs,
                                sourceEndMs = (inc.startMs + junction.overlapMs).coerceAtMost(inc.endMs),
                                timelineStartMs = junction.timelineStartMs,
                                volumePercent = 100f,
                                panBalance = a1PanBalance,
                                fadeInSec = junction.overlapMs / 1000f,
                                fadeOutSec = 0f
                            ),
                            effectiveGainPercent = a1GainPercent,
                            panBalance = a1PanBalance,
                            keyframes = emptyList()
                        )
                    )
                }
            }
        }

        val totalDur = chunks.maxOfOrNull { it.timelineOffsetMs + it.durationMs }
            ?: layout.totalDurationMs
        return Stage6ExportPlan(
            v1Layout = layout,
            videoChunks = chunks,
            incomingTransitionAudioPlacements = junctionAudioPlacements,
            outgoingJunctionFadeOutMsBySegmentIndex = junctionMap.mapValues { it.value.overlapMs },
            totalDurationMs = totalDur
        )
    }
}
