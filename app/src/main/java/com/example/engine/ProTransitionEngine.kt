package com.example.engine

import android.content.Context
import androidx.compose.ui.graphics.BlendMode
import java.util.UUID

enum class TransitionCategory(val displayName: String) {
    CINEMATIC("Cinematic & Film"),
    MOTION("Dynamic Motion"),
    DIGITAL("Digital & Glitch"),
    CREATIVE("Creative & 3D")
}

enum class TransitionDirection(val displayName: String) {
    LEFT("Left"),
    RIGHT("Right"),
    UP("Up"),
    DOWN("Down"),
    CENTER_ZOOM("Center Zoom"),
    ROTATION_CW("Clockwise 360°")
}

data class ProTransitionItem(
    val id: String,
    val name: String,
    val category: TransitionCategory,
    val description: String,
    val defaultDurationMs: Long = 800L,
    val defaultDirection: TransitionDirection = TransitionDirection.LEFT,
    val allowsBlur: Boolean = true,
    val allowsColorTint: Boolean = false
)

data class ActiveTransitionConfig(
    val transitionId: String = "cin_dissolve",
    val durationMs: Long = 800L,
    val direction: TransitionDirection = TransitionDirection.LEFT,
    val intensity: Float = 1.0f, // 0.1 to 2.0
    val motionBlurAmount: Float = 0.5f,
    val colorHex: Long = 0xFFFFFFFF
)

/**
 * ProTransitionEngine:
 * Multi-layer transition shader transforms and timeline clip junction compositing.
 */
class ProTransitionEngine(private val context: Context) {

    companion object {
        val ALL_TRANSITIONS = listOf(
            // Cinematic
            ProTransitionItem("cin_dissolve", "Cross Dissolve", TransitionCategory.CINEMATIC, "Smooth cinematic opacity blend between scenes"),
            ProTransitionItem("cin_film_burn", "35mm Film Burn", TransitionCategory.CINEMATIC, "Organic warm light leak flash with vintage film edge burn", allowsColorTint = true),
            ProTransitionItem("cin_lens_blur", "Lens Defocus", TransitionCategory.CINEMATIC, "Optical circular bokeh blur transition between scenes"),
            ProTransitionItem("cin_light_leak", "Golden Light Leak", TransitionCategory.CINEMATIC, "Anamorphic warm flare sweep across the cut", allowsColorTint = true),
            ProTransitionItem("cin_fade_black", "Fade to Obsidian Black", TransitionCategory.CINEMATIC, "Classic narrative scene change to black"),

            // Motion
            ProTransitionItem("mot_zoom_in", "Speed Zoom In", TransitionCategory.MOTION, "High-velocity forward warp into next scene"),
            ProTransitionItem("mot_zoom_out", "Warp Zoom Out", TransitionCategory.MOTION, "High-velocity backward pullback transition"),
            ProTransitionItem("mot_whip_pan", "Whip Pan Blur", TransitionCategory.MOTION, "Ultra fast directional motion blur camera flick"),
            ProTransitionItem("mot_slide_push", "Directional Push", TransitionCategory.MOTION, "Next clip pushes current clip offscreen"),
            ProTransitionItem("mot_spin_360", "Spin Rotation 360°", TransitionCategory.MOTION, "Fast rotational spin into next clip"),

            // Digital
            ProTransitionItem("dig_rgb_split", "RGB Glitch Split", TransitionCategory.DIGITAL, "Chromatic channel shift and digital scan line jitter"),
            ProTransitionItem("dig_pixelate", "Pixel Dissolve", TransitionCategory.DIGITAL, "Retro 8-bit dynamic pixel block expansion"),
            ProTransitionItem("dig_noise_static", "TV Static White Noise", TransitionCategory.DIGITAL, "Analog CRT signal interruption and static burst"),

            // Creative
            ProTransitionItem("cre_white_flash", "Strobe White Flash", TransitionCategory.CREATIVE, "High impact exposure blow-out on beat drop"),
            ProTransitionItem("cre_3d_flip", "3D Cube Flip", TransitionCategory.CREATIVE, "Spatial perspective 3D geometric card rotation"),
            ProTransitionItem("cre_circle_wipe", "Iris Circle Wipe", TransitionCategory.CREATIVE, "Expanding radial circular mask reveal")
        )
    }

    /**
     * Finds transition metadata by ID
     */
    fun getTransitionById(id: String): ProTransitionItem {
        return ALL_TRANSITIONS.firstOrNull { it.id == id } ?: ALL_TRANSITIONS.first()
    }
}
