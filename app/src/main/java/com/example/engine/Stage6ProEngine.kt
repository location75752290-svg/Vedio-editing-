package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import com.example.domain.model.ClipEffectsConfig
import com.example.domain.model.ClipTransitionConfig
import com.example.domain.model.ProjectCutItem
import com.example.domain.model.ProjectTextOverlay
import java.util.UUID
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// =============================================================================
// 1. REAL VIDEO TRANSITIONS — LAYOUT MATH & DETERMINISTIC EVALUATION
// =============================================================================

data class V1SegmentLayoutItem(
    val index: Int,
    val segment: ProjectCutItem,
    val timelineStartMs: Long,
    val timelineEndMs: Long,
    val incomingOverlapMs: Long,
    val outgoingOverlapMs: Long,
    val bodySourceStartMs: Long,
    val bodySourceEndMs: Long
) {
    val bodyDurationMs: Long get() = (bodySourceEndMs - bodySourceStartMs).coerceAtLeast(0L)
}

data class V1TransitionJunction(
    val junctionIndex: Int, // Junction between segment[junctionIndex] and segment[junctionIndex + 1]
    val outgoingSegment: ProjectCutItem,
    val incomingSegment: ProjectCutItem,
    val transition: ClipTransitionConfig,
    val timelineStartMs: Long,
    val timelineEndMs: Long,
    val overlapMs: Long
)

data class V1TimelineLayout(
    val items: List<V1SegmentLayoutItem>,
    val junctions: List<V1TransitionJunction>,
    val totalDurationMs: Long
)

data class TransitionVisualEvaluation(
    val transitionType: String,
    val rawProgress: Float,
    val easedProgress: Float,
    val outgoingAlpha: Float,
    val incomingAlpha: Float,
    val outgoingOffsetXFraction: Float,
    val outgoingOffsetYFraction: Float,
    val incomingOffsetXFraction: Float,
    val incomingOffsetYFraction: Float,
    val outgoingScale: Float,
    val incomingScale: Float,
    val wipeProgress: Float,
    val wipeDirection: String,
    val fadeToBlackDipAlpha: Float
)

object Stage6TransitionEngine {

    val REQUIRED_TRANSITION_TYPES = ClipTransitionConfig.ALL_REQUIRED_TYPES
    val DIRECTIONS = listOf("Left", "Right", "Up", "Down")
    const val MIN_DURATION_MS = 200L
    const val MAX_DURATION_MS = 2500L

    fun isInterClipOverlapTransition(type: String): Boolean {
        return type != ClipTransitionConfig.TYPE_NONE &&
            type != ClipTransitionConfig.TYPE_FADE_IN &&
            type != ClipTransitionConfig.TYPE_FADE_OUT
    }

    fun clampOverlapForPair(
        segA: ProjectCutItem,
        segB: ProjectCutItem,
        requestedMs: Long
    ): Long {
        val durA = (segA.endMs - segA.startMs).coerceAtLeast(0L)
        val durB = (segB.endMs - segB.startMs).coerceAtLeast(0L)
        val maxAllowed = min(durA / 2L, durB / 2L).coerceAtLeast(0L)
        if (maxAllowed < 120L) return 0L
        return requestedMs.coerceIn(120L.coerceAtMost(maxAllowed), maxAllowed.coerceAtMost(MAX_DURATION_MS))
    }

    /**
     * Builds the canonical V1 sequential timeline layout incorporating real overlap windows
     * for active inter-clip junctions. Boundary Fade In / Fade Out do not shorten timeline
     * duration; inter-clip transitions overlap outgoing tail with incoming head cleanly.
     */
    fun computeV1TimelineLayout(segments: List<ProjectCutItem>): V1TimelineLayout {
        if (segments.isEmpty()) {
            return V1TimelineLayout(emptyList(), emptyList(), 0L)
        }
        val overlaps = LongArray(max(0, segments.size - 1))
        for (i in 0 until segments.lastIndex) {
            val t = segments[i].transitionToNext
            if (t != null && t.isActive() && isInterClipOverlapTransition(t.type)) {
                overlaps[i] = clampOverlapForPair(segments[i], segments[i + 1], t.durationMs)
            }
        }

        val items = ArrayList<V1SegmentLayoutItem>(segments.size)
        val junctions = mutableListOf<V1TransitionJunction>()
        var cursorMs = 0L

        for (i in segments.indices) {
            val seg = segments[i]
            val segDur = (seg.endMs - seg.startMs).coerceAtLeast(0L)
            val inOverlap = if (i > 0) overlaps[i - 1] else 0L
            val outOverlap = if (i < segments.lastIndex) overlaps[i] else 0L

            // Ensure inOverlap + outOverlap never exceeds clip duration
            val clampedOut = if (inOverlap + outOverlap > segDur) {
                (segDur - inOverlap).coerceAtLeast(0L)
            } else {
                outOverlap
            }
            if (i < segments.lastIndex) overlaps[i] = clampedOut

            val segStartTimeline = cursorMs
            val segEndTimeline = segStartTimeline + segDur
            val bodyStartSrc = (seg.startMs + inOverlap).coerceAtMost(seg.endMs)
            val bodyEndSrc = (seg.endMs - clampedOut).coerceAtLeast(bodyStartSrc)

            items.add(
                V1SegmentLayoutItem(
                    index = i,
                    segment = seg,
                    timelineStartMs = segStartTimeline,
                    timelineEndMs = segEndTimeline,
                    incomingOverlapMs = inOverlap,
                    outgoingOverlapMs = clampedOut,
                    bodySourceStartMs = bodyStartSrc,
                    bodySourceEndMs = bodyEndSrc
                )
            )

            if (i < segments.lastIndex && clampedOut > 0L) {
                val trans = seg.transitionToNext!!
                val jStart = segEndTimeline - clampedOut
                junctions.add(
                    V1TransitionJunction(
                        junctionIndex = i,
                        outgoingSegment = seg,
                        incomingSegment = segments[i + 1],
                        transition = trans.copy(durationMs = clampedOut),
                        timelineStartMs = jStart,
                        timelineEndMs = segEndTimeline,
                        overlapMs = clampedOut
                    )
                )
                cursorMs = jStart
            } else {
                cursorMs = segEndTimeline
            }
        }

        val totalDur = items.lastOrNull()?.timelineEndMs ?: 0L
        return V1TimelineLayout(items = items, junctions = junctions, totalDurationMs = totalDur)
    }

    fun findJunctionAtTimelineMs(
        layout: V1TimelineLayout,
        timelineMs: Long
    ): Pair<V1TransitionJunction, Float>? {
        val j = layout.junctions.firstOrNull {
            timelineMs >= it.timelineStartMs && timelineMs <= it.timelineEndMs
        } ?: return null
        val p = ((timelineMs - j.timelineStartMs).toFloat() / j.overlapMs.coerceAtLeast(1L).toFloat())
            .coerceIn(0f, 1f)
        return j to p
    }

    /**
     * Evaluates active boundary Fade In or Fade Out opacity multiplier (1.0 = visible, 0.0 = black).
     */
    fun evaluateBoundaryFadeVisibility(
        layout: V1TimelineLayout,
        timelineMs: Long
    ): Float {
        var factor = 1f
        for (item in layout.items) {
            if (timelineMs < item.timelineStartMs || timelineMs > item.timelineEndMs) continue
            val localMs = timelineMs - item.timelineStartMs
            val segDur = (item.timelineEndMs - item.timelineStartMs).coerceAtLeast(1L)
            val fadeIn = item.segment.incomingTransition
            if (fadeIn != null && fadeIn.isActive() && fadeIn.type == ClipTransitionConfig.TYPE_FADE_IN) {
                val dur = fadeIn.durationMs.coerceIn(100L, segDur)
                if (localMs < dur) {
                    val t = smoothstep((localMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f))
                    factor = min(factor, t)
                }
            }
            val fadeOut = item.segment.transitionToNext
            if (fadeOut != null && fadeOut.isActive() && fadeOut.type == ClipTransitionConfig.TYPE_FADE_OUT) {
                val dur = fadeOut.durationMs.coerceIn(100L, segDur)
                val remaining = (item.timelineEndMs - timelineMs).coerceAtLeast(0L)
                if (remaining < dur) {
                    val t = smoothstep((remaining.toFloat() / dur.toFloat()).coerceIn(0f, 1f))
                    factor = min(factor, t)
                }
            }
        }
        return factor.coerceIn(0f, 1f)
    }

    fun smoothstep(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    /**
     * Pure mathematical specification for all 10 transition types, mirrored identically by
     * both GLSL ES shaders (`DualClipTransitionGlEffect` / `ClipBoundaryFadeGlEffect`)
     * and Compose preview (`LiveTransitionPreviewOverlay`).
     */
    fun evaluateTransitionTransforms(
        type: String,
        direction: String,
        rawProgress: Float
    ): TransitionVisualEvaluation {
        val t = smoothstep(rawProgress)
        return when (type) {
            ClipTransitionConfig.TYPE_FADE_IN -> TransitionVisualEvaluation(
                transitionType = type, rawProgress = rawProgress, easedProgress = t,
                outgoingAlpha = 0f, incomingAlpha = t,
                outgoingOffsetXFraction = 0f, outgoingOffsetYFraction = 0f,
                incomingOffsetXFraction = 0f, incomingOffsetYFraction = 0f,
                outgoingScale = 1f, incomingScale = 1f,
                wipeProgress = t, wipeDirection = direction,
                fadeToBlackDipAlpha = 1f - t
            )
            ClipTransitionConfig.TYPE_FADE_OUT -> TransitionVisualEvaluation(
                transitionType = type, rawProgress = rawProgress, easedProgress = t,
                outgoingAlpha = 1f - t, incomingAlpha = 0f,
                outgoingOffsetXFraction = 0f, outgoingOffsetYFraction = 0f,
                incomingOffsetXFraction = 0f, incomingOffsetYFraction = 0f,
                outgoingScale = 1f, incomingScale = 1f,
                wipeProgress = t, wipeDirection = direction,
                fadeToBlackDipAlpha = t
            )
            ClipTransitionConfig.TYPE_WIPE_LEFT -> TransitionVisualEvaluation(
                transitionType = type, rawProgress = rawProgress, easedProgress = t,
                outgoingAlpha = 1f, incomingAlpha = 1f,
                outgoingOffsetXFraction = 0f, outgoingOffsetYFraction = 0f,
                incomingOffsetXFraction = 0f, incomingOffsetYFraction = 0f,
                outgoingScale = 1f, incomingScale = 1f,
                wipeProgress = t, wipeDirection = "Left",
                fadeToBlackDipAlpha = 0f
            )
            ClipTransitionConfig.TYPE_WIPE_RIGHT -> TransitionVisualEvaluation(
                transitionType = type, rawProgress = rawProgress, easedProgress = t,
                outgoingAlpha = 1f, incomingAlpha = 1f,
                outgoingOffsetXFraction = 0f, outgoingOffsetYFraction = 0f,
                incomingOffsetXFraction = 0f, incomingOffsetYFraction = 0f,
                outgoingScale = 1f, incomingScale = 1f,
                wipeProgress = t, wipeDirection = "Right",
                fadeToBlackDipAlpha = 0f
            )
            ClipTransitionConfig.TYPE_WIPE_UP -> TransitionVisualEvaluation(
                transitionType = type, rawProgress = rawProgress, easedProgress = t,
                outgoingAlpha = 1f, incomingAlpha = 1f,
                outgoingOffsetXFraction = 0f, outgoingOffsetYFraction = 0f,
                incomingOffsetXFraction = 0f, incomingOffsetYFraction = 0f,
                outgoingScale = 1f, incomingScale = 1f,
                wipeProgress = t, wipeDirection = "Up",
                fadeToBlackDipAlpha = 0f
            )
            ClipTransitionConfig.TYPE_WIPE_DOWN -> TransitionVisualEvaluation(
                transitionType = type, rawProgress = rawProgress, easedProgress = t,
                outgoingAlpha = 1f, incomingAlpha = 1f,
                outgoingOffsetXFraction = 0f, outgoingOffsetYFraction = 0f,
                incomingOffsetXFraction = 0f, incomingOffsetYFraction = 0f,
                outgoingScale = 1f, incomingScale = 1f,
                wipeProgress = t, wipeDirection = "Down",
                fadeToBlackDipAlpha = 0f
            )
            ClipTransitionConfig.TYPE_SLIDE_LEFT -> TransitionVisualEvaluation(
                transitionType = type, rawProgress = rawProgress, easedProgress = t,
                outgoingAlpha = 1f, incomingAlpha = 1f,
                outgoingOffsetXFraction = -t, outgoingOffsetYFraction = 0f,
                incomingOffsetXFraction = 1f - t, incomingOffsetYFraction = 0f,
                outgoingScale = 1f, incomingScale = 1f,
                wipeProgress = t, wipeDirection = "Left",
                fadeToBlackDipAlpha = 0f
            )
            ClipTransitionConfig.TYPE_SLIDE_RIGHT -> TransitionVisualEvaluation(
                transitionType = type, rawProgress = rawProgress, easedProgress = t,
                outgoingAlpha = 1f, incomingAlpha = 1f,
                outgoingOffsetXFraction = t, outgoingOffsetYFraction = 0f,
                incomingOffsetXFraction = -(1f - t), incomingOffsetYFraction = 0f,
                outgoingScale = 1f, incomingScale = 1f,
                wipeProgress = t, wipeDirection = "Right",
                fadeToBlackDipAlpha = 0f
            )
            ClipTransitionConfig.TYPE_ZOOM -> {
                val isZoomOut = direction.equals("Out", ignoreCase = true)
                val outScale = if (isZoomOut) 1f - 0.35f * t else 1f + 0.45f * t
                val inScale = if (isZoomOut) 1.35f - 0.35f * t else 0.72f + 0.28f * t
                TransitionVisualEvaluation(
                    transitionType = type, rawProgress = rawProgress, easedProgress = t,
                    outgoingAlpha = 1f - t, incomingAlpha = t,
                    outgoingOffsetXFraction = 0f, outgoingOffsetYFraction = 0f,
                    incomingOffsetXFraction = 0f, incomingOffsetYFraction = 0f,
                    outgoingScale = outScale, incomingScale = inScale,
                    wipeProgress = t, wipeDirection = direction,
                    fadeToBlackDipAlpha = 0f
                )
            }
            else -> TransitionVisualEvaluation( // Cross Dissolve default
                transitionType = ClipTransitionConfig.TYPE_CROSS_DISSOLVE,
                rawProgress = rawProgress, easedProgress = t,
                outgoingAlpha = 1f - t, incomingAlpha = t,
                outgoingOffsetXFraction = 0f, outgoingOffsetYFraction = 0f,
                incomingOffsetXFraction = 0f, incomingOffsetYFraction = 0f,
                outgoingScale = 1f, incomingScale = 1f,
                wipeProgress = t, wipeDirection = direction,
                fadeToBlackDipAlpha = 0f
            )
        }
    }
}

// =============================================================================
// 2. MULTI-LAYER TEXT ENGINE (TIMELINE RENDER + PREVIEW / EXPORT PARITY)
// =============================================================================

data class TextLayerRenderState(
    val layer: ProjectTextOverlay,
    val visibleText: String,
    val effectiveAlpha: Float,
    val effectiveScale: Float,
    val offsetYNorm: Float
)

object Stage6TextEngine {

    val AVAILABLE_FONTS = listOf("Sans", "Serif", "Mono", "Bold", "Display", "Montserrat", "Poppins")
    val ALIGNMENTS = listOf("Left", "Center", "Right")
    val ENTRY_ANIMATIONS = listOf("None", "Fade In", "Pop In", "Slide Up", "Typewriter")
    val EXIT_ANIMATIONS = listOf("None", "Fade Out", "Slide Down", "Scale Down")
    val TEXT_ANIMATIONS = listOf("None", "Pulse", "Wave")

    /**
     * Pure Kotlin ARGB parser supporting `#RGB`, `#RRGGBB`, `#AARRGGBB` without relying
     * on `android.graphics.Color.parseColor` in JVM unit tests.
     */
    fun parseHexColorArgb(hex: String, fallbackArgb: Int = 0xFFFFFFFF.toInt()): Int {
        val clean = hex.trim().removePrefix("#")
        if (clean.isEmpty()) return fallbackArgb
        return runCatching {
            when (clean.length) {
                3 -> {
                    val r = clean[0].toString().repeat(2).toInt(16)
                    val g = clean[1].toString().repeat(2).toInt(16)
                    val b = clean[2].toString().repeat(2).toInt(16)
                    (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
                6 -> (0xFF000000L or clean.toLong(16)).toInt()
                8 -> clean.toLong(16).toInt()
                else -> fallbackArgb
            }
        }.getOrDefault(fallbackArgb)
    }

    fun evaluateLayerAtMs(layer: ProjectTextOverlay, timeMs: Long): TextLayerRenderState? {
        if (!layer.isEnabled || layer.text.isBlank()) return null
        val start = layer.startMs.coerceAtLeast(0L)
        val end = layer.endMs.coerceAtLeast(start + 1L)
        if (timeMs !in start..end) return null

        val dur = (end - start).coerceAtLeast(1L)
        val elapsed = (timeMs - start).coerceAtLeast(0L)
        val remaining = (end - timeMs).coerceAtLeast(0L)
        val entryWindow = min(360L, dur / 3L).coerceAtLeast(80L)
        val exitWindow = min(360L, dur / 3L).coerceAtLeast(80L)

        var animAlpha = 1f
        var animScale = 1f
        var offsetY = 0f
        var visibleText = layer.text

        when (layer.entryAnimation) {
            "Fade In" -> if (elapsed < entryWindow) {
                animAlpha *= (elapsed.toFloat() / entryWindow.toFloat()).coerceIn(0f, 1f)
            }
            "Pop In" -> if (elapsed < entryWindow) {
                val p = (elapsed.toFloat() / entryWindow.toFloat()).coerceIn(0f, 1f)
                animScale *= (0.65f + 0.35f * p)
                animAlpha *= p
            }
            "Slide Up" -> if (elapsed < entryWindow) {
                val p = (elapsed.toFloat() / entryWindow.toFloat()).coerceIn(0f, 1f)
                offsetY += (1f - p) * 0.08f
                animAlpha *= p
            }
            "Typewriter" -> if (elapsed < entryWindow * 2L) {
                val p = (elapsed.toFloat() / (entryWindow * 2L).toFloat()).coerceIn(0f, 1f)
                val chars = (layer.text.length * p).toInt().coerceIn(1, layer.text.length)
                visibleText = layer.text.substring(0, chars)
            }
        }

        when (layer.exitAnimation) {
            "Fade Out" -> if (remaining < exitWindow) {
                animAlpha *= (remaining.toFloat() / exitWindow.toFloat()).coerceIn(0f, 1f)
            }
            "Slide Down" -> if (remaining < exitWindow) {
                val p = (remaining.toFloat() / exitWindow.toFloat()).coerceIn(0f, 1f)
                offsetY += (1f - p) * 0.08f
                animAlpha *= p
            }
            "Scale Down" -> if (remaining < exitWindow) {
                val p = (remaining.toFloat() / exitWindow.toFloat()).coerceIn(0f, 1f)
                animScale *= (0.65f + 0.35f * p)
                animAlpha *= p
            }
        }

        if (layer.textAnimation == "Pulse") {
            val phase = ((elapsed % 900L) / 900f) * 2f * PI.toFloat()
            animScale *= (1f + 0.06f * sin(phase))
        } else if (layer.textAnimation == "Wave") {
            val phase = ((elapsed % 1100L) / 1100f) * 2f * PI.toFloat()
            offsetY += 0.012f * sin(phase)
        }

        return TextLayerRenderState(
            layer = layer,
            visibleText = visibleText,
            effectiveAlpha = (layer.opacity.coerceIn(0f, 1f) * animAlpha).coerceIn(0f, 1f),
            effectiveScale = (layer.scale.coerceIn(0.25f, 4f) * animScale).coerceIn(0.15f, 5f),
            offsetYNorm = offsetY
        )
    }

    fun activeLayersAtMs(layers: List<ProjectTextOverlay>, timeMs: Long): List<TextLayerRenderState> {
        return layers
            .sortedBy { it.zOrder }
            .mapNotNull { evaluateLayerAtMs(it, timeMs) }
    }

    fun duplicateLayer(source: ProjectTextOverlay, maxDurationMs: Long): ProjectTextOverlay {
        val dur = (source.endMs - source.startMs).coerceAtLeast(MultitrackTimelineEngine.MIN_TEXT_DURATION_MS)
        val shiftedStart = (source.startMs + 250L).coerceAtMost((maxDurationMs - dur).coerceAtLeast(0L))
        return source.copy(
            id = "txt_${UUID.randomUUID().toString().take(6)}",
            startMs = shiftedStart,
            endMs = (shiftedStart + dur).coerceAtLeast(shiftedStart + MultitrackTimelineEngine.MIN_TEXT_DURATION_MS),
            positionX = (source.positionX + 0.04f).coerceIn(0.1f, 0.9f),
            positionY = (source.positionY + 0.06f).coerceIn(0.1f, 0.9f),
            zOrder = source.zOrder + 1
        )
    }

    fun reorderLayerZ(
        layers: List<ProjectTextOverlay>,
        targetId: String,
        bringForward: Boolean
    ): List<ProjectTextOverlay> {
        val sorted = layers.sortedBy { it.zOrder }.mapIndexed { idx, item -> item.copy(zOrder = idx) }.toMutableList()
        val idx = sorted.indexOfFirst { it.id == targetId }
        if (idx < 0) return layers
        val swapIdx = if (bringForward) idx + 1 else idx - 1
        if (swapIdx !in sorted.indices) return sorted
        val tmp = sorted[idx]
        sorted[idx] = sorted[swapIdx].copy(zOrder = idx)
        sorted[swapIdx] = tmp.copy(zOrder = swapIdx)
        return sorted
    }

    fun multiTextCacheKey(
        layers: List<ProjectTextOverlay>,
        timeMs: Long,
        width: Int,
        height: Int
    ): Any? {
        val active = activeLayersAtMs(layers, timeMs)
        if (active.isEmpty()) return null
        return listOf(
            width,
            height,
            active.map { st ->
                listOf(
                    st.layer.id,
                    st.visibleText,
                    st.layer.positionX,
                    st.layer.positionY,
                    st.layer.colorHex,
                    st.layer.fontSizeSp,
                    st.layer.fontStyle,
                    st.layer.backgroundColorHex,
                    st.layer.strokeColorHex,
                    st.layer.strokeWidth,
                    st.layer.shadowEnabled,
                    st.layer.rotationDegrees,
                    st.layer.alignment,
                    st.layer.zOrder,
                    (st.effectiveAlpha * 50f).toInt(),
                    (st.effectiveScale * 50f).toInt(),
                    (st.offsetYNorm * 200f).toInt()
                )
            }
        )
    }

    /**
     * Renders ALL active text layers simultaneously in ascending [zOrder] onto a single Bitmap
     * matched to export video dimensions [width]x[height].
     */
    fun renderMultiTextLayersBitmap(
        layers: List<ProjectTextOverlay>,
        timeMs: Long,
        width: Int = 1080,
        height: Int = 1920
    ): Bitmap {
        val safeW = width.coerceAtLeast(2)
        val safeH = height.coerceAtLeast(2)
        val states = activeLayersAtMs(layers, timeMs)
        if (states.isEmpty()) return EmptyOverlayBitmapHolder.get()

        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scaleFactor = (minOf(safeW, safeH) / 1080f).coerceIn(0.35f, 2.2f)

        for (state in states) {
            val layer = state.layer
            val alphaInt = (state.effectiveAlpha * 255f).toInt().coerceIn(0, 255)
            if (alphaInt == 0) continue

            val typeface = when (layer.fontStyle) {
                "Serif" -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
                "Mono" -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                "Display", "Bold", "Montserrat", "Poppins" -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                else -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = parseHexColorArgb(layer.colorHex, 0xFFFFFFFF.toInt())
                alpha = alphaInt
                textSize = (layer.fontSizeSp * 2.4f * scaleFactor).coerceAtLeast(18f)
                this.typeface = typeface
                textAlign = when (layer.alignment) {
                    "Left" -> Paint.Align.LEFT
                    "Right" -> Paint.Align.RIGHT
                    else -> Paint.Align.CENTER
                }
                if (layer.shadowEnabled) {
                    setShadowLayer(8f * scaleFactor, 0f, 3f * scaleFactor, android.graphics.Color.argb(alphaInt, 0, 0, 0))
                }
            }

            val cx = (layer.positionX.coerceIn(0.05f, 0.95f) * safeW)
            val cy = ((layer.positionY + state.offsetYNorm).coerceIn(0.05f, 0.95f) * safeH)

            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(layer.rotationDegrees)
            canvas.scale(state.effectiveScale, state.effectiveScale)

            val text = state.visibleText
            val metrics = fillPaint.fontMetrics
            val textWidth = fillPaint.measureText(text).coerceAtLeast(20f)
            val textHeight = (metrics.descent - metrics.ascent).coerceAtLeast(fillPaint.textSize)

            // Draw optional background rounded box
            val bgArgb = parseHexColorArgb(layer.backgroundColorHex, 0)
            if ((bgArgb ushr 24) > 0) {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = bgArgb
                    alpha = (((bgArgb ushr 24) and 0xFF) * state.effectiveAlpha).toInt().coerceIn(0, 255)
                    style = Paint.Style.FILL
                }
                val padX = 24f * scaleFactor
                val padY = 12f * scaleFactor
                val left = when (layer.alignment) {
                    "Left" -> -padX
                    "Right" -> -textWidth - padX
                    else -> -textWidth / 2f - padX
                }
                val right = left + textWidth + padX * 2f
                val rect = RectF(left, metrics.ascent - padY, right, metrics.descent + padY)
                canvas.drawRoundRect(rect, 16f * scaleFactor, 16f * scaleFactor, bgPaint)
            }

            val drawY = -(metrics.ascent + metrics.descent) / 2f

            // Draw optional stroke outline BEFORE fill text
            if (layer.strokeWidth > 0.2f) {
                val strokePaint = Paint(fillPaint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = layer.strokeWidth * 2.2f * scaleFactor
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                    color = parseHexColorArgb(layer.strokeColorHex, 0xFF000000.toInt())
                    alpha = alphaInt
                    clearShadowLayer()
                }
                canvas.drawText(text, 0f, drawY, strokePaint)
            }

            canvas.drawText(text, 0f, drawY, fillPaint)
            canvas.restore()
        }

        return bitmap
    }
}

// =============================================================================
// 3. VIDEO PiP & V2 OVERLAY ENGINE
// =============================================================================

data class PipOverlaySettingsSpec(
    val ndcAnchorX: Float,
    val ndcAnchorY: Float,
    val scale: Float,
    val rotationDegrees: Float,
    val alpha: Float,
    val isVisible: Boolean
)

object Stage6PipEngine {

    val CORNER_PRESETS = listOf("Top-Left", "Top-Right", "Bottom-Left", "Bottom-Right", "Center")
    val CROP_MODES = listOf("Fit", "Fill", "16:9", "1:1", "Circle")

    fun applyCornerPreset(preset: String): Pair<Float, Float> = when (preset) {
        "Top-Left" -> 0.22f to 0.22f
        "Top-Right" -> 0.78f to 0.22f
        "Bottom-Left" -> 0.22f to 0.78f
        "Center" -> 0.50f to 0.50f
        else -> 0.78f to 0.78f // Bottom-Right
    }

    /**
     * Converts normalized UI anchor `[0..1]` (top-left origin) to Media3 OpenGL NDC `[-1..+1]`.
     */
    fun computeMedia3NdcAnchor(anchorX: Float, anchorY: Float): Pair<Float, Float> {
        val xNdc = (anchorX.coerceIn(0.05f, 0.95f) * 2f) - 1f
        val yNdc = 1f - (anchorY.coerceIn(0.05f, 0.95f) * 2f)
        return xNdc to yNdc
    }

    fun computeOverlaySettingsAtMs(
        clip: TimelineOverlayClip,
        timelineMs: Long
    ): PipOverlaySettingsSpec {
        val active = clip.isEnabled &&
            clip.uri.isNotBlank() &&
            timelineMs >= clip.timelineStartMs &&
            timelineMs <= clip.endMs
        val (nx, ny) = computeMedia3NdcAnchor(clip.anchorX, clip.anchorY)
        return PipOverlaySettingsSpec(
            ndcAnchorX = nx,
            ndcAnchorY = ny,
            scale = clip.scale.coerceIn(0.10f, 1.25f),
            rotationDegrees = clip.rotationDegrees,
            alpha = if (active) clip.opacity.coerceIn(0f, 1f) else 0f,
            isVisible = active
        )
    }

    fun activeOverlaysAtMs(
        overlays: List<TimelineOverlayClip>,
        timelineMs: Long
    ): List<TimelineOverlayClip> {
        return overlays
            .filter { it.isEnabled && it.uri.isNotBlank() && timelineMs in it.timelineStartMs..it.endMs }
            .sortedBy { it.zOrder }
    }

    /**
     * Flags when concurrent hardware video decoders could be strained (> 2 enabled Video PiPs,
     * since V1 already holds 1 decoder on most Android devices).
     */
    fun exceedsRecommendedVideoPipDecoders(overlays: List<TimelineOverlayClip>): Boolean {
        return overlays.count { it.isVideo && it.isEnabled } > 2
    }

    fun reorderOverlayZ(
        overlays: List<TimelineOverlayClip>,
        targetId: String,
        bringForward: Boolean
    ): List<TimelineOverlayClip> {
        val sorted = overlays.sortedBy { it.zOrder }.mapIndexed { idx, item -> item.copy(zOrder = idx) }.toMutableList()
        val idx = sorted.indexOfFirst { it.id == targetId }
        if (idx < 0) return overlays
        val swapIdx = if (bringForward) idx + 1 else idx - 1
        if (swapIdx !in sorted.indices) return sorted
        val tmp = sorted[idx]
        sorted[idx] = sorted[swapIdx].copy(zOrder = idx)
        sorted[swapIdx] = tmp.copy(zOrder = swapIdx)
        return sorted
    }

    /**
     * Upgrades pre-Stage-6 legacy `pipOverlayUri` into `overlayClips` automatically when needed.
     */
    fun migrateLegacyPipIfNeeded(
        legacyPipUri: String,
        overlayClips: List<TimelineOverlayClip>,
        defaultDurationMs: Long
    ): List<TimelineOverlayClip> {
        if (legacyPipUri.isBlank() || overlayClips.any { it.uri == legacyPipUri }) {
            return overlayClips
        }
        return overlayClips + TimelineOverlayClip(
            id = "v2_legacy_pip",
            label = "PiP Overlay",
            uri = legacyPipUri,
            isVideo = false,
            timelineStartMs = 0L,
            durationMs = defaultDurationMs.coerceAtLeast(TimelineOverlayClip.MIN_CLIP_DURATION_MS),
            opacity = 0.95f,
            scale = 0.34f,
            anchorX = 0.78f,
            anchorY = 0.78f,
            cornerPreset = "Bottom-Right",
            zOrder = overlayClips.size
        )
    }
}

// =============================================================================
// 4. PER-CLIP EFFECTS & ADJUSTMENTS ENGINE
// =============================================================================

object Stage6PerClipEffectsEngine {

    fun toSerpProGrade(effects: ClipEffectsConfig?): SerpProGradeConfig {
        if (effects == null || !effects.enabled) return SerpProGradeConfig()
        return SerpProGradeConfig.fromLegacyValues(
            adjBrightness = effects.brightness,
            adjContrast = effects.contrast,
            adjSaturation = effects.saturation,
            adjWarmth = effects.warmth,
            adjTint = effects.tint,
            adjHighlights = effects.highlights,
            adjShadows = effects.shadows,
            adjSharpen = effects.sharpen,
            adjFade = effects.fade,
            adjVignette = effects.vignette,
            adjGrain = effects.grain
        )
    }

    fun effectsSummaryParts(
        segment: ProjectCutItem,
        isActiveSegment: Boolean = false,
        hasActiveGlobalGradeFallback: Boolean = false
    ): List<String> = buildList {
        if (segment.colorGrading?.hasActiveGrading() == true || (isActiveSegment && hasActiveGlobalGradeFallback)) {
            add("Color Grade")
        }
        if (segment.filterName.isNotBlank() && segment.filterName != "Normal") {
            add(segment.filterName)
        }
        val fx = segment.clipEffects
        if (fx != null && fx.enabled) {
            if (fx.capCutFx.isNotBlank() && fx.capCutFx != "None") add(fx.capCutFx)
            if (fx.blurAmount > 0.5f) add("Blur ${fx.blurAmount.toInt()}")
            if (fx.hasActiveAdjustments()) add("Adjust")
            if (fx.clipAnimation.isNotBlank() && fx.clipAnimation != "None") add(fx.clipAnimation)
        }
    }
}
