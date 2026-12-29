package com.example.engine

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Snapshot of DSP parameters executed by [SerpDspAudioProcessor] via [RealAudioProcessingEngine].
 * Shared identically by ExoPlayer live preview, Audio Studio preview, and Media3 Transformer export.
 */
data class SerpDspRuntimeConfig(
    val gainPercent: Float = 100f,
    val panBalance: Float = 0f, // -1.0 (Left) .. +1.0 (Right)
    val fadeInSec: Float = 0f,
    val fadeOutSec: Float = 0f,
    val totalDurationMs: Long = 0L,
    val keyframes: List<AudioVolumeKeyframe> = emptyList(),
    val eqConfig: AudioEqConfig = AudioEqConfig(),
    val nrConfig: NoiseReductionConfig = NoiseReductionConfig(),
    val effectsConfig: AudioEffectsConfig = AudioEffectsConfig(),
    val duckingConfig: AudioDuckingConfig = AudioDuckingConfig(),
    val limiterEnabled: Boolean = true,
    val forceStereoOutput: Boolean = true
) {
    fun hasActiveProcessing(): Boolean {
        val hasEq = eqConfig.bands.any { it.isEnabled && abs(it.gainDb) >= 0.05f }
        val hasFx = effectsConfig.reverbAmount > 0.001f
        return abs(gainPercent - 100f) > 0.5f ||
            abs(panBalance) > 0.01f ||
            fadeInSec > 0.01f ||
            (fadeOutSec > 0.01f && totalDurationMs > 0L) ||
            keyframes.isNotEmpty() ||
            hasEq ||
            nrConfig.enabled ||
            hasFx
    }
}

/**
 * Media3 PCM-16 [BaseAudioProcessor] backed directly by [RealAudioProcessingEngine] and [AudioDspState].
 * Preserves biquad EQ state, circular echo/delay lines, and noise gate envelopes across chunk boundaries.
 */
@OptIn(UnstableApi::class)
class SerpDspAudioProcessor(
    initialConfig: SerpDspRuntimeConfig = SerpDspRuntimeConfig(),
    private val alwaysActiveInGraph: Boolean = false
) : BaseAudioProcessor() {

    @Volatile
    var runtimeConfig: SerpDspRuntimeConfig = initialConfig

    private val dspState = AudioDspState()
    private var framesProcessed: Long = 0L

    @Volatile
    private var playbackBaseTimeMs: Long = 0L

    fun syncPlaybackPositionMs(positionMs: Long) {
        playbackBaseTimeMs = positionMs.coerceAtLeast(0L)
        framesProcessed = 0L
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioFormat.NOT_SET
        }
        val cfg = runtimeConfig
        if (!alwaysActiveInGraph && !cfg.hasActiveProcessing()) {
            return AudioFormat.NOT_SET
        }
        val outChannels = if (
            inputAudioFormat.channelCount == 1 &&
            (cfg.forceStereoOutput || abs(cfg.panBalance) > 0.01f)
        ) {
            2
        } else {
            inputAudioFormat.channelCount.coerceIn(1, 2)
        }
        dspState.ensureFormat(inputAudioFormat.sampleRate, outChannels)
        return AudioFormat(inputAudioFormat.sampleRate, outChannels, C.ENCODING_PCM_16BIT)
    }

    override fun isActive(): Boolean {
        return super.isActive() && (alwaysActiveInGraph || runtimeConfig.hasActiveProcessing())
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val inChannels = inputAudioFormat.channelCount.coerceIn(1, 2)
        val outChannels = outputAudioFormat.channelCount.coerceIn(1, 2)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)

        val rawInput = ByteArray(remaining)
        inputBuffer.get(rawInput)

        val alignedPcm = if (inChannels != outChannels) {
            RealAudioProcessingEngine.convertChannelCount(rawInput, inChannels, outChannels)
        } else {
            rawInput
        }

        val cfg = runtimeConfig
        val currentMs = playbackBaseTimeMs + (framesProcessed * 1000L) / sampleRate
        val currentUs = playbackBaseTimeMs * 1000L + (framesProcessed * 1_000_000L) / sampleRate
        val effectiveEffects = cfg.effectsConfig.copy(
            fadeInSec = cfg.fadeInSec.coerceAtLeast(cfg.effectsConfig.fadeInSec),
            fadeOutSec = cfg.fadeOutSec.coerceAtLeast(cfg.effectsConfig.fadeOutSec)
        )

        val processed = if (cfg.hasActiveProcessing() || !cfg.limiterEnabled) {
            RealAudioProcessingEngine.processPcm16Buffer(
                pcmBytes = alignedPcm,
                byteCount = alignedPcm.size,
                sampleRate = sampleRate,
                channelCount = outChannels,
                currentTimeMs = currentMs,
                totalDurationMs = cfg.totalDurationMs,
                eqConfig = cfg.eqConfig,
                nrConfig = cfg.nrConfig,
                effectsConfig = effectiveEffects,
                duckingConfig = cfg.duckingConfig,
                keyframes = cfg.keyframes,
                dspState = dspState,
                sidechainLevelLinear = 0.0,
                limiterEnabled = cfg.limiterEnabled,
                panBalance = cfg.panBalance,
                baseGain = (cfg.gainPercent / 100f).coerceIn(0f, 4f),
                currentTimeUs = currentUs
            )
        } else {
            // Limiter pass-through guard when audio is active in ExoPlayer sink
            alignedPcm
        }

        val bytesPerOutFrame = outChannels * 2
        if (bytesPerOutFrame > 0) {
            framesProcessed += (processed.size / bytesPerOutFrame).toLong()
        }

        val outBuf = replaceOutputBuffer(processed.size)
        outBuf.put(processed)
        outBuf.flip()
    }

    override fun onFlush() {
        framesProcessed = 0L
        dspState.reset()
    }

    override fun onReset() {
        framesProcessed = 0L
        dspState.reset()
    }
}

/**
 * Planned placement for a multi-track audio clip with exact timeline offset padding.
 */
data class ExportAudioPlacement(
    val trackType: AudioTrackType,
    val clip: AudioClipItem,
    val effectiveGainPercent: Float,
    val panBalance: Float,
    val keyframes: List<AudioVolumeKeyframe>
)

/**
 * Deterministic representation of a gap + item sequence used by tests and Media3 export.
 */
data class TimelineAudioLaneSpec(
    val segments: List<TimelineAudioLaneEntry>
)

sealed class TimelineAudioLaneEntry {
    data class SilenceGap(val durationMs: Long) : TimelineAudioLaneEntry()
    data class ClipItem(val placement: ExportAudioPlacement) : TimelineAudioLaneEntry()
}

/**
 * Unified timeline audio coordinator shared between live playback, Audio Studio preview,
 * and Media3 Transformer export composition.
 */
object AudioTimelineCoordinator {

    fun trackIdFor(type: AudioTrackType): String = when (type) {
        AudioTrackType.ORIGINAL_VIDEO -> TimelineTrackIds.A1_VIDEO_AUDIO
        AudioTrackType.BACKGROUND_MUSIC -> TimelineTrackIds.A2_MUSIC
        AudioTrackType.VOICEOVER -> TimelineTrackIds.A3_VOICEOVER
        AudioTrackType.SOUND_EFFECT -> TimelineTrackIds.A4_SFX
    }

    fun isAnySoloActive(audioStudio: AudioStudioConfig): Boolean =
        audioStudio.tracks.any { it.isSolo }

    fun isTrackAudible(
        track: AudioTrackItem,
        multitrackState: MultitrackTimelineState,
        anySoloActive: Boolean
    ): Boolean {
        val timelineKey = trackIdFor(track.type)
        if (track.isMuted || multitrackState.isTrackMuted(timelineKey)) return false
        if (anySoloActive && !track.isSolo) return false
        return true
    }

    fun isA1VideoAudioAudible(
        audioStudio: AudioStudioConfig,
        multitrackState: MultitrackTimelineState
    ): Boolean {
        if (multitrackState.isTrackMuted(TimelineTrackIds.A1_VIDEO_AUDIO)) return false
        val a1Track = audioStudio.tracks.firstOrNull { it.type == AudioTrackType.ORIGINAL_VIDEO }
        if (a1Track?.isMuted == true) return false
        val anySolo = isAnySoloActive(audioStudio)
        if (anySolo) {
            return a1Track?.isSolo == true
        }
        return true
    }

    fun effectiveA1Pan(audioStudio: AudioStudioConfig): Float =
        audioStudio.tracks.firstOrNull { it.type == AudioTrackType.ORIGINAL_VIDEO }?.panBalance ?: 0f

    fun effectiveA1TrackGain(audioStudio: AudioStudioConfig): Float =
        audioStudio.tracks.firstOrNull { it.type == AudioTrackType.ORIGINAL_VIDEO }?.trackGain ?: 100f

    /**
     * Ensures [AudioStudioConfig.tracks] contains an editable A1 Original Video track when user enters Audio Studio.
     */
    fun ensureOriginalVideoTrack(config: AudioStudioConfig, durationMs: Long): AudioStudioConfig {
        if (config.tracks.any { it.type == AudioTrackType.ORIGINAL_VIDEO }) return config
        val a1Track = AudioTrackItem(
            id = "track_a1_orig",
            name = "A1 Video Audio",
            type = AudioTrackType.ORIGINAL_VIDEO,
            trackGain = 100f,
            panBalance = 0f,
            isMuted = false,
            isSolo = false,
            clips = listOf(
                AudioClipItem(
                    id = "a1_orig_clip",
                    title = "Original Video Audio",
                    uri = "",
                    sourceStartMs = 0L,
                    sourceEndMs = durationMs.coerceAtLeast(1000L),
                    timelineStartMs = 0L
                )
            )
        )
        return config.copy(tracks = listOf(a1Track) + config.tracks)
    }

    /**
     * Computes speech/voiceover active intervals (from unmuted A3 Voiceover clips) and converts them into
     * smooth volume ducking keyframes for A2 Music tracks when [AudioDuckingConfig.enabled] is true.
     */
    fun computeDuckingKeyframesForClip(
        targetClip: AudioClipItem,
        audioStudio: AudioStudioConfig
    ): List<AudioVolumeKeyframe> {
        val base = targetClip.keyframes
        val duck = audioStudio.ducking
        if (!duck.enabled) return base

        val dialogueWindows = audioStudio.tracks
            .filter { it.type == AudioTrackType.VOICEOVER && !it.isMuted }
            .flatMap { it.clips }
            .filter { !it.isMuted && it.durationMs > 0L }
            .map { it.timelineStartMs to (it.timelineStartMs + it.durationMs) }
            .sortedBy { it.first }

        if (dialogueWindows.isEmpty()) return base

        val duckPercent = (RealAudioProcessingEngine.dbToLinear(duck.reductionDb.coerceIn(-24f, -3f)) * 100.0)
            .toFloat()
            .coerceIn(5f, 95f)
        val attack = duck.attackMs.coerceIn(10L, 500L)
        val release = duck.releaseMs.coerceIn(50L, 2000L)

        val clipStart = targetClip.timelineStartMs
        val clipEnd = clipStart + targetClip.durationMs
        val generated = mutableListOf<AudioVolumeKeyframe>()

        for ((dStart, dEnd) in dialogueWindows) {
            if (dEnd + release < clipStart || dStart - attack > clipEnd) continue
            val localStart = (dStart - clipStart).coerceAtLeast(0L)
            val localEnd = (dEnd - clipStart).coerceAtMost(targetClip.durationMs)
            generated.add(AudioVolumeKeyframe(id = "dk_pre_$localStart", timeMs = (localStart - attack).coerceAtLeast(0L), gainPercent = 100f))
            generated.add(AudioVolumeKeyframe(id = "dk_in_$localStart", timeMs = localStart, gainPercent = duckPercent))
            generated.add(AudioVolumeKeyframe(id = "dk_hold_$localEnd", timeMs = localEnd, gainPercent = duckPercent))
            generated.add(AudioVolumeKeyframe(id = "dk_out_$localEnd", timeMs = (localEnd + release).coerceAtMost(targetClip.durationMs), gainPercent = 100f))
        }
        return if (base.isEmpty()) generated else (base + generated).sortedBy { it.timeMs }
    }

    /**
     * Evaluates instantaneous live-preview ducking multiplier (0.05..1.0) at timeline position [playheadMs]
     * for A2 music clips when an unmuted A3 voiceover clip overlaps [playheadMs].
     */
    fun liveDuckingMultiplierAtMs(
        playheadMs: Long,
        audioStudio: AudioStudioConfig
    ): Float {
        val duck = audioStudio.ducking
        if (!duck.enabled) return 1f
        val voActive = audioStudio.tracks
            .filter { it.type == AudioTrackType.VOICEOVER && !it.isMuted }
            .flatMap { it.clips }
            .any { !it.isMuted && playheadMs in it.timelineStartMs..(it.timelineStartMs + it.durationMs) }
        if (!voActive) return 1f
        return RealAudioProcessingEngine.dbToLinear(duck.reductionDb.coerceIn(-24f, -3f))
            .toFloat()
            .coerceIn(0.05f, 0.95f)
    }

    /**
     * Packs placed audio clips into minimum non-overlapping lanes containing explicit [TimelineAudioLaneEntry.SilenceGap]
     * entries whenever `timelineStartMs > laneCursorMs`. Fixes the Stage 4 defect where A3/A4 started at 0ms!
     */
    fun buildTimelineAudioLanes(placements: List<ExportAudioPlacement>): List<TimelineAudioLaneSpec> {
        if (placements.isEmpty()) return emptyList()
        val sorted = placements.sortedBy { it.clip.timelineStartMs.coerceAtLeast(0L) }
        val laneCursors = mutableListOf<Long>()
        val laneLists = mutableListOf<MutableList<TimelineAudioLaneEntry>>()

        for (p in sorted) {
            val start = p.clip.timelineStartMs.coerceAtLeast(0L)
            val dur = p.clip.durationMs.coerceAtLeast(1L)
            var assignedLane = -1
            for (i in laneCursors.indices) {
                if (laneCursors[i] <= start) {
                    assignedLane = i
                    break
                }
            }
            if (assignedLane < 0) {
                laneCursors.add(0L)
                laneLists.add(mutableListOf())
                assignedLane = laneLists.lastIndex
            }
            val gap = start - laneCursors[assignedLane]
            if (gap > 0L) {
                laneLists[assignedLane].add(TimelineAudioLaneEntry.SilenceGap(gap))
            }
            laneLists[assignedLane].add(TimelineAudioLaneEntry.ClipItem(p))
            laneCursors[assignedLane] = start + dur
        }
        return laneLists.map { TimelineAudioLaneSpec(it) }
    }

    /**
     * Builds real Media3 [EditedMediaItemSequence] lanes preserving exact timelineStartMs gaps for Transformer export.
     */
    @OptIn(UnstableApi::class)
    fun buildMedia3OffsetAudioSequences(
        placements: List<ExportAudioPlacement>,
        maxTimelineDurationMs: Long
    ): List<EditedMediaItemSequence> {
        val lanes = buildTimelineAudioLanes(placements)
        return lanes.mapNotNull { lane ->
            val builder = EditedMediaItemSequence.Builder()
            var hasClip = false
            for (entry in lane.segments) {
                when (entry) {
                    is TimelineAudioLaneEntry.SilenceGap -> {
                        if (entry.durationMs > 0L) {
                            builder.addGap(entry.durationMs * 1000L)
                        }
                    }
                    is TimelineAudioLaneEntry.ClipItem -> {
                        val p = entry.placement
                        val startClipMs = p.clip.sourceStartMs.coerceAtLeast(0L)
                        val remainingTimelineMs = (maxTimelineDurationMs - p.clip.timelineStartMs.coerceAtLeast(0L))
                            .coerceAtLeast(100L)
                        val clampedDurationMs = p.clip.durationMs.coerceAtMost(remainingTimelineMs).coerceAtLeast(100L)
                        val endClipMs = startClipMs + clampedDurationMs

                        val mediaItem = MediaItem.Builder()
                            .setUri(Uri.parse(p.clip.uri))
                            .setClippingConfiguration(
                                MediaItem.ClippingConfiguration.Builder()
                                    .setStartPositionMs(startClipMs)
                                    .setEndPositionMs(endClipMs)
                                    .build()
                            )
                            .build()

                        val dspProc = SerpDspAudioProcessor(
                            initialConfig = SerpDspRuntimeConfig(
                                gainPercent = p.effectiveGainPercent,
                                panBalance = p.panBalance,
                                fadeInSec = p.clip.fadeInSec,
                                fadeOutSec = p.clip.fadeOutSec,
                                totalDurationMs = clampedDurationMs,
                                keyframes = p.keyframes,
                                eqConfig = AudioEqConfig(), // Global EQ runs once on Composition master graph
                                nrConfig = NoiseReductionConfig(),
                                effectsConfig = AudioEffectsConfig(),
                                duckingConfig = AudioDuckingConfig(),
                                limiterEnabled = false, // Master limiter runs once on Composition output
                                forceStereoOutput = true
                            ),
                            alwaysActiveInGraph = false
                        )
                        val edited = EditedMediaItem.Builder(mediaItem)
                            .setRemoveVideo(true)
                            .apply {
                                if (dspProc.runtimeConfig.hasActiveProcessing()) {
                                    setEffects(Effects(listOf(dspProc as AudioProcessor), emptyList()))
                                }
                            }
                            .build()
                        builder.addItem(edited)
                        hasClip = true
                    }
                }
            }
            if (hasClip) builder.build() else null
        }
    }

    fun isUriReadable(context: Context, uriString: String): Boolean {
        if (uriString.isBlank()) return false
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase()
        return if (scheme == "file" || scheme == null) {
            val path = uri.path ?: uriString
            File(path).let { it.exists() && it.isFile && it.length() > 0L }
        } else {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { true } ?: false
            }.getOrDefault(false)
        }
    }
}
