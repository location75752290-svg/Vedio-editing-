package com.example.engine

import android.content.Context
import com.example.domain.model.TtvMusicConfig
import java.util.UUID

data class MusicScorePreset(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val mood: String,
    val genre: String,
    val bpm: Int,
    val description: String,
    val sampleUri: String = "android.resource://com.example/raw/score_cinematic"
)

data class SfxAssetItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: String, // Cinematic, Ambient, Action, Tech, Nature
    val iconName: String,
    val durationMs: Long = 1500L,
    val assetUri: String = "android.resource://com.example/raw/sfx_sample"
)

/**
 * AIMusicProvider:
 * Curates adaptive AI music score moods, genres, tempo mappings,
 * and licensed sound effects for multi-scene video assembly.
 */
class AIMusicProvider(private val context: Context) {

    companion object {
        val ALL_MUSIC_PRESETS = listOf(
            MusicScorePreset(
                title = "Dawn of Triumph",
                mood = "Motivational & Inspiring",
                genre = "Hybrid Orchestral",
                bpm = 120,
                description = "Uplifting piano building into powerful cinematic strings and brass climax"
            ),
            MusicScorePreset(
                title = "Cyber Pulse 2099",
                mood = "Futuristic & Tech",
                genre = "Cyberpunk Synthwave",
                bpm = 128,
                description = "Driving analog synth basslines with glitchy arpeggios and punchy rhythm"
            ),
            MusicScorePreset(
                title = "Emotional Horizons",
                mood = "Emotional & Heartfelt",
                genre = "Acoustic Cinematic",
                bpm = 85,
                description = "Intimate warm solo cello and soft ambient piano harmonies"
            ),
            MusicScorePreset(
                title = "Titan's March",
                mood = "Epic & Heroic",
                genre = "Hollywood Action",
                bpm = 135,
                description = "Massive orchestral percussion, deep brass stabs, and choral swells"
            ),
            MusicScorePreset(
                title = "Shadow In The Dark",
                mood = "Suspense & Tension",
                genre = "Dark Ambient",
                bpm = 70,
                description = "Dissonant sub-bass drones, metallic textures, and ticking clock pulses"
            ),
            MusicScorePreset(
                title = "Midnight Coffee",
                mood = "Chill & Relaxing",
                genre = "Lo-Fi Beats",
                bpm = 82,
                description = "Warm vinyl crackle, gentle jazz chords, and mellow laid-back drums"
            ),
            MusicScorePreset(
                title = "Silicon Valley Rise",
                mood = "Corporate & Innovative",
                genre = "Modern Tech Pop",
                bpm = 118,
                description = "Clean muted electric guitars, crisp claps, and modern upbeat melody"
            ),
            MusicScorePreset(
                title = "Wanderlust Echoes",
                mood = "Travel & Adventure",
                genre = "Indie Folk Ambient",
                bpm = 105,
                description = "Airy acoustic strumming, whistling textures, and soaring vistas"
            ),
            MusicScorePreset(
                title = "Level Up Arena",
                mood = "Gaming & Hype",
                genre = "Glitch Bass / EDM",
                bpm = 140,
                description = "High energy drop with heavy 808 subs and aggressive lead synths"
            )
        )

        val ALL_SOUND_EFFECTS = listOf(
            SfxAssetItem(name = "Cinematic Whoosh", category = "Transition", iconName = "air", durationMs = 800L),
            SfxAssetItem(name = "Sub Bass Boom / Impact", category = "Impact", iconName = "graphic_eq", durationMs = 1800L),
            SfxAssetItem(name = "Mechanical Keyboard Click", category = "Tech", iconName = "keyboard", durationMs = 1200L),
            SfxAssetItem(name = "Camera Shutter Flash", category = "Tech", iconName = "camera", durationMs = 600L),
            SfxAssetItem(name = "Thunderstorm & Rain", category = "Nature", iconName = "thunderstorm", durationMs = 4000L),
            SfxAssetItem(name = "Gentle Wind Breeze", category = "Nature", iconName = "air", durationMs = 3500L),
            SfxAssetItem(name = "Glitch Data Static", category = "Tech", iconName = "wifi_tethering", durationMs = 750L),
            SfxAssetItem(name = "Audience Applause", category = "Crowd", iconName = "groups", durationMs = 2500L),
            SfxAssetItem(name = "Heavy Cinematic Door Slam", category = "Impact", iconName = "meeting_room", durationMs = 1100L),
            SfxAssetItem(name = "Heartbeat Thump", category = "Suspense", iconName = "favorite", durationMs = 1600L)
        )
    }

    /**
     * Resolves matching music score based on mood keyword
     */
    fun findScoreByMood(mood: String): MusicScorePreset {
        return ALL_MUSIC_PRESETS.firstOrNull {
            it.mood.contains(mood, ignoreCase = true) || it.genre.contains(mood, ignoreCase = true)
        } ?: ALL_MUSIC_PRESETS.first()
    }

    /**
     * Resolves suggested SFX based on scene action keyword
     */
    fun findSfxByKeyword(keyword: String): SfxAssetItem {
        return ALL_SOUND_EFFECTS.firstOrNull {
            it.name.contains(keyword, ignoreCase = true) || it.category.contains(keyword, ignoreCase = true)
        } ?: ALL_SOUND_EFFECTS.first()
    }
}
