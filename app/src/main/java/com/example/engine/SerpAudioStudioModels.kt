package com.example.engine

import android.content.Context
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class AudioTrackType(val label: String) {
    ORIGINAL_VIDEO("Video Audio"),
    BACKGROUND_MUSIC("Music Track"),
    SOUND_EFFECT("SFX Track"),
    VOICEOVER("Voiceover")
}

data class AudioVolumeKeyframe(
    @SerializedName("id") val id: String = "kf_${UUID.randomUUID().toString().take(6)}",
    @SerializedName("timeMs") val timeMs: Long,
    @SerializedName("gainPercent") val gainPercent: Float = 100f // 0f..200f
)

data class AudioClipItem(
    @SerializedName("id") val id: String = "ac_${UUID.randomUUID().toString().take(6)}",
    @SerializedName("title") val title: String,
    @SerializedName("uri") val uri: String = "",
    @SerializedName("sourceStartMs") val sourceStartMs: Long = 0L,
    @SerializedName("sourceEndMs") val sourceEndMs: Long = 5000L,
    @SerializedName("timelineStartMs") val timelineStartMs: Long = 0L,
    @SerializedName("volumePercent") val volumePercent: Float = 100f, // 0..200%
    @SerializedName("panBalance") val panBalance: Float = 0f, // -1.0 (left) to +1.0 (right)
    @SerializedName("isMuted") val isMuted: Boolean = false,
    @SerializedName("keyframes") val keyframes: List<AudioVolumeKeyframe> = emptyList(),
    @SerializedName("fadeInSec") val fadeInSec: Float = 0f,
    @SerializedName("fadeOutSec") val fadeOutSec: Float = 0f
) {
    val durationMs: Long get() = (sourceEndMs - sourceStartMs).coerceAtLeast(0L)
}

data class AudioTrackItem(
    @SerializedName("id") val id: String = "at_${UUID.randomUUID().toString().take(6)}",
    @SerializedName("name") val name: String,
    @SerializedName("type") val type: AudioTrackType = AudioTrackType.BACKGROUND_MUSIC,
    @SerializedName("trackGain") val trackGain: Float = 100f, // 0..200%
    @SerializedName("panBalance") val panBalance: Float = 0f, // -1..1
    @SerializedName("isMuted") val isMuted: Boolean = false,
    @SerializedName("isSolo") val isSolo: Boolean = false,
    @SerializedName("clips") val clips: List<AudioClipItem> = emptyList(),
    var pcmSamples: ShortArray = ShortArray(0)
) {
    val volume: Float get() = trackGain / 100f
    val pan: Float get() = panBalance
    val mute: Boolean get() = isMuted
    val solo: Boolean get() = isSolo
}

data class AudioEqBand(
    @SerializedName("bandIndex") val bandIndex: Int,
    @SerializedName("name") val name: String,
    @SerializedName("frequencyHz") val frequencyHz: Float,
    @SerializedName("gainDb") val gainDb: Float = 0f, // -24dB to +24dB
    @SerializedName("qFactor") val qFactor: Float = 1.4f,
    @SerializedName("isEnabled") val isEnabled: Boolean = true
)

data class AudioEqConfig(
    @SerializedName("presetName") val presetName: String = "Flat",
    @SerializedName("bands") val bands: List<AudioEqBand> = listOf(
        AudioEqBand(0, "Bass", 80f, 0f, 1.4f, true),
        AudioEqBand(1, "Low-Mid", 300f, 0f, 1.4f, true),
        AudioEqBand(2, "Mid", 1000f, 0f, 1.4f, true),
        AudioEqBand(3, "High-Mid", 3000f, 0f, 1.4f, true),
        AudioEqBand(4, "Treble", 10000f, 0f, 1.4f, true)
    )
) {
    companion object {
        fun getPreset(name: String): AudioEqConfig = when (name) {
            "Voice Clarity" -> AudioEqConfig("Voice Clarity", listOf(
                AudioEqBand(0, "Bass", 80f, -4f, 1.4f, true),
                AudioEqBand(1, "Low-Mid", 300f, -2f, 1.4f, true),
                AudioEqBand(2, "Mid", 1000f, 3f, 1.4f, true),
                AudioEqBand(3, "High-Mid", 3000f, 5f, 1.4f, true),
                AudioEqBand(4, "Treble", 10000f, 2f, 1.4f, true)
            ))
            "Bass Boost" -> AudioEqConfig("Bass Boost", listOf(
                AudioEqBand(0, "Bass", 80f, 8f, 1.2f, true),
                AudioEqBand(1, "Low-Mid", 300f, 3f, 1.4f, true),
                AudioEqBand(2, "Mid", 1000f, 0f, 1.4f, true),
                AudioEqBand(3, "High-Mid", 3000f, 0f, 1.4f, true),
                AudioEqBand(4, "Treble", 10000f, 1f, 1.4f, true)
            ))
            "Podcast" -> AudioEqConfig("Podcast", listOf(
                AudioEqBand(0, "Bass", 80f, -3f, 1.4f, true),
                AudioEqBand(1, "Low-Mid", 300f, 1f, 1.4f, true),
                AudioEqBand(2, "Mid", 1000f, 4f, 1.4f, true),
                AudioEqBand(3, "High-Mid", 3000f, 3f, 1.4f, true),
                AudioEqBand(4, "Treble", 10000f, -1f, 1.4f, true)
            ))
            "Music" -> AudioEqConfig("Music", listOf(
                AudioEqBand(0, "Bass", 80f, 4f, 1.4f, true),
                AudioEqBand(1, "Low-Mid", 300f, 1f, 1.4f, true),
                AudioEqBand(2, "Mid", 1000f, 0f, 1.4f, true),
                AudioEqBand(3, "High-Mid", 3000f, 2f, 1.4f, true),
                AudioEqBand(4, "Treble", 10000f, 4f, 1.4f, true)
            ))
            else -> AudioEqConfig("Flat", listOf(
                AudioEqBand(0, "Bass", 80f, 0f, 1.4f, true),
                AudioEqBand(1, "Low-Mid", 300f, 0f, 1.4f, true),
                AudioEqBand(2, "Mid", 1000f, 0f, 1.4f, true),
                AudioEqBand(3, "High-Mid", 3000f, 0f, 1.4f, true),
                AudioEqBand(4, "Treble", 10000f, 0f, 1.4f, true)
            ))
        }
    }
}

data class NoiseReductionConfig(
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName("strength") val strength: Float = 0.5f, // 0..1
    @SerializedName("sensitivity") val sensitivity: Float = 0.6f, // 0..1
    @SerializedName("noiseGateThresholdDb") val noiseGateThresholdDb: Float = -45f, // -60dB to -20dB
    @SerializedName("profileStartMs") val profileStartMs: Long = 0L,
    @SerializedName("profileDurationMs") val profileDurationMs: Long = 400L
)

data class AudioEffectsConfig(
    @SerializedName("fadeInSec") val fadeInSec: Float = 0f, // 0..5s
    @SerializedName("fadeOutSec") val fadeOutSec: Float = 0f, // 0..5s
    @SerializedName("reverbAmount") val reverbAmount: Float = 0f, // 0..1
    @SerializedName("echoDelayMs") val echoDelayMs: Long = 250L, // 50..1000ms
    @SerializedName("echoFeedback") val echoFeedback: Float = 0.3f, // 0..0.8
    @SerializedName("pitchShiftSemitones") val pitchShiftSemitones: Float = 0f, // -12 to +12
    @SerializedName("playbackSpeed") val playbackSpeed: Float = 1.0f // 0.5x to 2.0x
)

data class AudioDuckingConfig(
    @SerializedName("enabled") val enabled: Boolean = false,
    @SerializedName("thresholdDb") val thresholdDb: Float = -28f, // -40dB to -10dB
    @SerializedName("reductionDb") val reductionDb: Float = -12f, // -24dB to -3dB
    @SerializedName("attackMs") val attackMs: Long = 50L, // 10..500ms
    @SerializedName("releaseMs") val releaseMs: Long = 300L // 50..2000ms
)

data class AudioStudioConfig(
    @SerializedName("id") val id: String = "asc_${UUID.randomUUID().toString().take(6)}",
    @SerializedName("masterVolume") val masterVolume: Float = 100f, // 0..200%
    @SerializedName("masterLimiterEnabled") val masterLimiterEnabled: Boolean = true,
    @SerializedName("tracks") val tracks: List<AudioTrackItem> = emptyList(),
    @SerializedName("eq") val eq: AudioEqConfig = AudioEqConfig(),
    @SerializedName("noiseReduction") val noiseReduction: NoiseReductionConfig = NoiseReductionConfig(),
    @SerializedName("effects") val effects: AudioEffectsConfig = AudioEffectsConfig(),
    @SerializedName("ducking") val ducking: AudioDuckingConfig = AudioDuckingConfig(),
    @SerializedName("sidecarFileName") val sidecarFileName: String = ""
) {
    fun hasActiveAudioProcessing(): Boolean =
        masterVolume != 100f || tracks.isNotEmpty() || noiseReduction.enabled || effects.fadeInSec > 0f || effects.fadeOutSec > 0f || effects.reverbAmount > 0f || effects.echoFeedback > 0f || abs(effects.pitchShiftSemitones) > 0.05f || ducking.enabled || eq.presetName != "Flat"
}

object AudioStudioSidecarStore {
    private const val DIR_NAME = "audio_studio_data"
    private val gson = Gson()
    private val SAFE_NAME_REGEX = Regex("[^a-zA-Z0-9_\\-]")

    fun sidecarDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    fun buildFileName(projectId: String, clipId: String): String {
        val safeProj = projectId.replace(SAFE_NAME_REGEX, "_").take(32).ifBlank { "proj" }
        val safeClip = clipId.replace(SAFE_NAME_REGEX, "_").take(32).ifBlank { "clip" }
        return "aud_${safeProj}_${safeClip}.json"
    }

    fun saveConfig(context: Context, fileName: String, config: AudioStudioConfig): Result<File> = runCatching {
        val dir = sidecarDir(context)
        val cleanName = File(fileName).name.ifBlank { "aud_default.json" }
        val target = File(dir, cleanName)
        val tmp = File(dir, "$cleanName.tmp")
        tmp.writeText(gson.toJson(config))
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        target
    }

    fun loadConfig(context: Context, fileName: String): AudioStudioConfig? {
        if (fileName.isBlank()) return null
        val target = File(sidecarDir(context), File(fileName).name)
        if (!target.exists() || target.length() <= 0L) return null
        return runCatching {
            gson.fromJson(target.readText(), AudioStudioConfig::class.java)
        }.getOrNull()
    }

    fun deleteSidecar(context: Context, fileName: String) {
        if (fileName.isBlank()) return
        runCatching {
            val target = File(sidecarDir(context), File(fileName).name)
            if (target.exists()) target.delete()
        }
    }
}

fun formatAudioTimeMs(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSec = safe / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val millis = (safe % 1000L) / 100L
    return String.format("%d:%02d.%d", mins, secs, millis)
}
