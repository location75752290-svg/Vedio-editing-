package com.example.engine

import com.example.domain.model.CameraDirectionType
import com.example.domain.model.TextToVideoScene
import java.util.Locale

/**
 * CinematicShotDirectorEngine:
 * Automates professional cinematography parameters for every scene in VisionCut AI 3.0:
 * - Shot type & Camera angle
 * - Lens focal length & Aperture / Bokeh simulation
 * - Dynamic camera movement with automated scene-type matching
 * - Composition & Framing
 * - Prompted Camera Specification honesty labeling
 */
object CinematicShotDirectorEngine {

    enum class CinematicShotType(val displayName: String, val promptDescription: String) {
        ESTABLISHING_SHOT("Establishing Shot", "epic expansive establishing shot, wide vista introducing geographical context and grand scale"),
        EXTREME_WIDE("Extreme Wide", "extreme wide angle view, massive environment scale with tiny subject framing"),
        WIDE("Wide Shot", "wide shot, full subject visible in complete environmental setting with balanced negative space"),
        MEDIUM_WIDE("Medium Wide", "medium wide cowboy shot, framed from mid-thigh up with clear context"),
        MEDIUM("Medium Shot", "classic cinematic medium shot, waist-up framing with balanced subject presence"),
        MEDIUM_CLOSE("Medium Close", "medium close-up, chest-up framing highlighting emotional posture"),
        CLOSE_UP("Close Up", "intimate cinematic close-up, expressive facial nuances, shallow depth of field"),
        EXTREME_CLOSE_UP("Extreme Close Up", "extreme macro close-up, high-detail focus on eyes or key story prop"),
        OVER_SHOULDER("Over Shoulder", "cinematic over-the-shoulder framing creating dialogue tension and spatial depth"),
        POV("POV (Point of View)", "first-person subjective point-of-view camera framing"),
        LOW_ANGLE("Low Angle", "commanding low angle looking up, dramatic towering presence and heroic authority"),
        HIGH_ANGLE("High Angle", "high angle perspective looking down, vulnerability and contextual layout"),
        TOP_DOWN("Top Down", "overhead 90-degree bird's eye view, geometrical planar composition"),
        DUTCH_ANGLE("Dutch Angle", "canted dutch tilt angle inducing psychological tension and disorientation"),
        TRACKING_SHOT("Tracking Shot", "kinetic tracking camera dynamically matching subject velocity")
    }

    enum class CinematicLens(val focalLength: String, val fieldOfView: String, val description: String) {
        LENS_18MM("18mm", "100° Ultra-Wide", "Expansive architectural perspective, sweeping horizons, dynamic optical distortion"),
        LENS_24MM("24mm", "84° Wide", "Cinematic landscape and establishing master shots, deep environmental context"),
        LENS_28MM("28mm", "75° Moderate Wide", "Documentary realism, street photography aesthetic with balanced scale"),
        LENS_35MM("35mm", "63° Classic Story", "Natural human vision, Hollywood narrative benchmark for dialogue and interaction"),
        LENS_50MM("50mm", "47° Standard Prime", "Zero optical distortion, true-to-life perspective matching the human eye"),
        LENS_85MM("85mm", "28° Portrait Prime", "Flattering facial compression, creamy shallow depth of field and subject pop"),
        LENS_135MM("135mm", "18° Telephoto", "Intense background compression, intimate isolated emotional close-ups")
    }

    enum class CameraMotionType(val displayName: String, val visualPrompt: String) {
        STATIC("Static Locked-Off", "locked-off tripod stillness, rock-solid composition"),
        PUSH_IN("Push In", "slow deliberate push-in toward the subject, escalating intimacy"),
        PULL_OUT("Pull Out", "smooth cinematic pull-out revealing broader environmental context"),
        DOLLY("Dolly", "fluid dolly tracking along custom track with rich foreground parallax"),
        ORBIT("Orbit 360", "sweeping circular 3D orbit around the subject"),
        PAN("Pan", "smooth horizontal camera pan tracking across the scene"),
        TILT("Tilt", "vertical camera tilt revealing scale from bottom to top"),
        TRACKING("Tracking", "high-speed kinetic tracking camera locked onto subject motion"),
        CRANE("Crane / Jib", "majestic vertical crane boom elevation with sweeping perspective shift"),
        HANDHELD("Handheld Organic", "natural organic handheld movement, subtle realistic camera breathing"),
        DRONE("Aerial Drone", "smooth sweeping aerial drone flight with forward drifting horizon"),
        SLOW_ZOOM("Slow Zoom", "subtle hypnotic slow optical zoom building narrative suspense"),
        FAST_ZOOM("Fast Zoom / Crash", "rapid dramatic crash zoom for sudden visceral impact"),
        ARC("Arc Shot", "curved semi-circular arc motion emphasizing spatial depth")
    }

    enum class ApertureSim(val fStop: String, val bokehDescription: String) {
        F_1_4("f/1.4", "Ultra-shallow depth of field, creamy circular bokeh balls, dreamy background melt"),
        F_1_8("f/1.8", "Shallow cinematic portrait depth of field, crisp subject separation"),
        F_2_8("f/2.8", "Standard cinema prime balance, sharp subject with soft environmental separation"),
        F_4_0("f/4.0", "Moderate depth of field, clear midground context with gentle background roll-off"),
        F_8_0("f/8.0", "Deep focus landscape clarity, foreground and background sharp"),
        F_16("f/16", "Hyperfocal deep focus, pin-sharp edge-to-edge clarity")
    }

    data class CinematicShotConfig(
        val shotType: CinematicShotType = CinematicShotType.MEDIUM,
        val cameraAngle: String = "Eye Level",
        val lens: CinematicLens = CinematicLens.LENS_35MM,
        val aperture: ApertureSim = ApertureSim.F_2_8,
        val focusDistanceMeters: Float = 2.0f,
        val bokehIntensityPercent: Int = 75,
        val motionType: CameraMotionType = CameraMotionType.PUSH_IN,
        val motionDirection: String = "Forward",
        val motionSpeed: String = "Slow Cinematic (0.5x)",
        val motionIntensity: Float = 0.5f,
        val motionSmoothness: Float = 0.85f,
        val framing: String = "Rule of Thirds, subject aligned right third",
        val subjectPosition: String = "Center-Right",
        val depthOfFieldStyle: String = "Cinematic Shallow Bokeh",
        val lighting: String = "Rembrandt lighting with soft volumetric amber fill and cool rim light",
        val composition: String = "Dynamic leading lines converging on subject",
        val isManualOverride: Boolean = false
    )

    /**
     * Automatically determines cinematic shot parameters based on scene text,
     * narrative position (first scene = establishing, middle dialogue = close up, etc.),
     * and visual intent.
     */
    fun analyzeAndRecommendShot(
        scene: TextToVideoScene,
        sceneIndex: Int,
        totalScenes: Int
    ): CinematicShotConfig {
        val text = (scene.visualDescription + " " + scene.narrationText + " " + scene.dialogue).lowercase(Locale.ROOT)

        val recommendedShotType = when {
            sceneIndex == 0 || text.contains("city") || text.contains("skyline") || text.contains("landscape") -> CinematicShotType.ESTABLISHING_SHOT
            text.contains("macro") || text.contains("eye") || text.contains("tear") || text.contains("detail") -> CinematicShotType.EXTREME_CLOSE_UP
            text.contains("whisper") || text.contains("confess") || text.contains("emotion") || text.contains("cry") -> CinematicShotType.CLOSE_UP
            text.contains("chase") || text.contains("run") || text.contains("speed") || text.contains("fight") -> CinematicShotType.TRACKING_SHOT
            text.contains("look down") || text.contains("bird") || text.contains("map") -> CinematicShotType.TOP_DOWN
            text.contains("heroic") || text.contains("tower") || text.contains("giant") || text.contains("powerful") -> CinematicShotType.LOW_ANGLE
            text.contains("talk") || text.contains("conversation") || text.contains("interview") -> CinematicShotType.MEDIUM_CLOSE
            text.contains("dutch") || text.contains("insane") || text.contains("chaos") -> CinematicShotType.DUTCH_ANGLE
            else -> CinematicShotType.MEDIUM
        }

        val recommendedLens = when (recommendedShotType) {
            CinematicShotType.ESTABLISHING_SHOT, CinematicShotType.EXTREME_WIDE -> CinematicLens.LENS_18MM
            CinematicShotType.WIDE, CinematicShotType.TOP_DOWN -> CinematicLens.LENS_24MM
            CinematicShotType.MEDIUM_WIDE, CinematicShotType.TRACKING_SHOT -> CinematicLens.LENS_28MM
            CinematicShotType.MEDIUM, CinematicShotType.POV -> CinematicLens.LENS_35MM
            CinematicShotType.MEDIUM_CLOSE, CinematicShotType.LOW_ANGLE, CinematicShotType.HIGH_ANGLE -> CinematicLens.LENS_50MM
            CinematicShotType.CLOSE_UP, CinematicShotType.OVER_SHOULDER -> CinematicLens.LENS_85MM
            CinematicShotType.EXTREME_CLOSE_UP -> CinematicLens.LENS_135MM
            CinematicShotType.DUTCH_ANGLE -> CinematicLens.LENS_28MM
        }

        val recommendedMotion = when {
            text.contains("talk") || text.contains("intimate") || text.contains("realize") || text.contains("emotion") -> CameraMotionType.PUSH_IN
            text.contains("chase") || text.contains("action") || text.contains("run") -> CameraMotionType.TRACKING
            text.contains("reveal") || text.contains("leaving") || text.contains("goodbye") -> CameraMotionType.PULL_OUT
            text.contains("explore") || text.contains("wonder") || text.contains("360") -> CameraMotionType.ORBIT
            text.contains("aerial") || text.contains("high above") -> CameraMotionType.DRONE
            text.contains("tension") || text.contains("shock") -> CameraMotionType.SLOW_ZOOM
            sceneIndex == 0 -> CameraMotionType.CRANE
            else -> CameraMotionType.DOLLY
        }

        val recommendedAperture = when (recommendedLens) {
            CinematicLens.LENS_85MM, CinematicLens.LENS_135MM -> ApertureSim.F_1_4
            CinematicLens.LENS_50MM -> ApertureSim.F_1_8
            CinematicLens.LENS_35MM -> ApertureSim.F_2_8
            CinematicLens.LENS_28MM -> ApertureSim.F_4_0
            CinematicLens.LENS_24MM, CinematicLens.LENS_18MM -> ApertureSim.F_8_0
        }

        val recommendedLighting = when {
            text.contains("cyber") || text.contains("neon") -> "Cyberpunk volumetric neon rim light with atmospheric smog"
            text.contains("night") || text.contains("shadow") -> "Low-key film noir lighting with dramatic deep shadows and hard edge light"
            text.contains("sunset") || text.contains("golden") || text.contains("morning") -> "Golden hour warm directional sunlight with lens flare"
            text.contains("studio") || text.contains("podcast") || text.contains("interview") -> "High-key 3-point softbox studio lighting, clean skin wrap"
            else -> "Cinematic Hollywood Rembrandt lighting with subtle volumetric haze"
        }

        return CinematicShotConfig(
            shotType = recommendedShotType,
            cameraAngle = if (recommendedShotType == CinematicShotType.LOW_ANGLE) "Low Angle (Heroic)" else if (recommendedShotType == CinematicShotType.HIGH_ANGLE) "High Angle" else "Eye Level",
            lens = recommendedLens,
            aperture = recommendedAperture,
            bokehIntensityPercent = if (recommendedAperture == ApertureSim.F_1_4) 90 else 60,
            motionType = recommendedMotion,
            motionDirection = if (recommendedMotion == CameraMotionType.PUSH_IN) "Forward Push" else "Lateral Dolly",
            motionSpeed = "Slow Cinematic (0.5x)",
            motionIntensity = 0.5f,
            motionSmoothness = 0.9f,
            framing = if (recommendedShotType == CinematicShotType.CLOSE_UP) "Center Isolated" else "Rule of Thirds",
            subjectPosition = "Center Stage",
            depthOfFieldStyle = "${recommendedAperture.fStop} bokeh simulation",
            lighting = recommendedLighting,
            composition = "Dynamic leading lines, cinematic depth layers"
        )
    }

    /**
     * Formats the camera specifications for inclusion in provider prompts.
     * HONESTY RULE: When the provider does not support physical lens execution,
     * it is formatted as "Prompted Camera Specification".
     */
    fun formatPromptForProvider(
        config: CinematicShotConfig,
        providerSupportsNativeCamera: Boolean = false
    ): String {
        val label = if (providerSupportsNativeCamera) "Physical Camera Rig" else "Prompted Camera Specification"
        return "[$label: ${config.shotType.displayName}, ${config.lens.focalLength} lens at ${config.aperture.fStop}, " +
                "${config.motionType.displayName} camera move, ${config.lighting}, ${config.composition}]"
    }

    /**
     * Map to existing CameraDirectionType enum for backwards compatibility
     */
    fun toCameraDirectionType(motion: CameraMotionType): CameraDirectionType = mapMotionToDirection(motion)

    fun mapMotionToDirection(motion: CameraMotionType): CameraDirectionType {
        return when (motion) {
            CameraMotionType.STATIC -> CameraDirectionType.WIDE_SHOT
            CameraMotionType.PUSH_IN -> CameraDirectionType.DOLLY_IN
            CameraMotionType.PULL_OUT -> CameraDirectionType.DOLLY_OUT
            CameraMotionType.DOLLY -> CameraDirectionType.TRACKING_SHOT
            CameraMotionType.ORBIT, CameraMotionType.ARC -> CameraDirectionType.ORBIT
            CameraMotionType.PAN -> CameraDirectionType.PAN_RIGHT
            CameraMotionType.TILT -> CameraDirectionType.TILT_UP
            CameraMotionType.TRACKING -> CameraDirectionType.TRACKING_SHOT
            CameraMotionType.CRANE -> CameraDirectionType.HIGH_ANGLE
            CameraMotionType.HANDHELD -> CameraDirectionType.HANDHELD
            CameraMotionType.DRONE -> CameraDirectionType.DRONE_SHOT
            CameraMotionType.SLOW_ZOOM -> CameraDirectionType.DOLLY_IN
            CameraMotionType.FAST_ZOOM -> CameraDirectionType.DOLLY_IN
        }
    }
}
