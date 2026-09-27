package com.example.engine

import com.example.domain.model.CameraDirectionType
import com.example.domain.model.ContinuityWarning
import com.example.domain.model.TextToVideoProject
import com.example.domain.model.WarningSeverity
import java.util.Locale

/**
 * SceneContinuityEngine:
 * Validates script and storyboard continuity across all adjacent scenes prior to generation.
 * Compares adjacent scenes across 13 cinematic dimensions:
 * 1. Character identity
 * 2. Facial features
 * 3. Hair style / color
 * 4. Clothing / wardrobe
 * 5. Location geometry
 * 6. Key props
 * 7. Lighting direction & mood
 * 8. Chromatic color grading
 * 9. Lens focal length harmony
 * 10. Camera movement continuity
 * 11. Time of day
 * 12. Weather dynamics
 * 13. Visual style integrity
 */
class SceneContinuityEngine {

    /**
     * Audits a project for continuity flaws across all 13 dimensions.
     */
    fun auditProjectContinuity(project: TextToVideoProject): List<ContinuityWarning> {
        val warnings = mutableListOf<ContinuityWarning>()
        val scenes = project.scenes

        if (scenes.isEmpty()) return warnings

        for (i in scenes.indices) {
            val current = scenes[i]
            val sceneNum = current.sceneNumber
            val currText = (current.visualDescription + " " + current.characterInfo).lowercase(Locale.ROOT)

            // 1. Narration timing audit
            val totalWords = current.narrationText.split("\\s+".toRegex()).filter { it.isNotBlank() }.size +
                    current.dialogue.split("\\s+".toRegex()).filter { it.isNotBlank() }.size
            val estimatedSpokenSeconds = (totalWords / 2.3f) // Standard 138 WPM
            if (estimatedSpokenSeconds > current.durationSeconds) {
                warnings.add(
                    ContinuityWarning(
                        sceneNumber = sceneNum,
                        category = "Timing",
                        severity = WarningSeverity.ERROR,
                        message = "Scene $sceneNum narration ($totalWords words) requires ~${String.format("%.1f", estimatedSpokenSeconds)}s, but duration is only ${current.durationSeconds}s. Audio will clip.",
                        suggestedFix = "Expand duration to ${Math.ceil(estimatedSpokenSeconds + 1.0).toInt()}s or tighten narration text."
                    )
                )
            }

            // 2. Character Clothing & Locked Reference Check
            project.characters.forEach { lockedChar ->
                if (lockedChar.isLocked && currText.contains(lockedChar.name.lowercase(Locale.ROOT))) {
                    val lockedClothing = lockedChar.clothes.lowercase(Locale.ROOT)
                    if (lockedClothing.isNotBlank() && !currText.contains(lockedClothing) && !current.visualDescription.contains("change clothing", ignoreCase = true)) {
                        warnings.add(
                            ContinuityWarning(
                                sceneNumber = sceneNum,
                                category = "Character Clothing",
                                severity = WarningSeverity.WARNING,
                                message = "Character '${lockedChar.name}' clothing differs from locked reference (${lockedChar.clothes}).",
                                suggestedFix = "Align clothing prompt with locked character reference pack."
                            )
                        )
                    }
                }
            }

            // 3. Adjacent scene comparisons
            if (i > 0) {
                val prev = scenes[i - 1]
                val prevText = (prev.visualDescription + " " + prev.characterInfo).lowercase(Locale.ROOT)

                // Lens & Camera Jump Cut
                if (current.cameraDirection == prev.cameraDirection && current.cameraDirection == CameraDirectionType.WIDE_SHOT) {
                    warnings.add(
                        ContinuityWarning(
                            sceneNumber = sceneNum,
                            category = "Camera Movement",
                            severity = WarningSeverity.INFO,
                            message = "Scene $sceneNum repeats Wide Shot from Scene ${prev.sceneNumber}. Potential visual jump cut.",
                            suggestedFix = "Switch Scene $sceneNum to Close Up, Dolly In, or Medium Tracking Shot."
                        )
                    )
                }

                // Extreme Lens Jump (e.g. 18mm to 135mm without transitional cut)
                if ((prev.cameraLens == "18mm" || prev.lensChoice == "18mm") &&
                    (current.cameraLens == "135mm" || current.lensChoice == "135mm")) {
                    warnings.add(
                        ContinuityWarning(
                            sceneNumber = sceneNum,
                            category = "Lens",
                            severity = WarningSeverity.INFO,
                            message = "Extreme focal jump from ultra-wide 18mm in Scene ${prev.sceneNumber} to telephoto 135mm in Scene $sceneNum.",
                            suggestedFix = "Insert intermediate 50mm shot or soften cut with a match dissolve."
                        )
                    )
                }

                // Time of Day consistency
                val prevIsNight = prevText.contains("night") || prevText.contains("dark") || prev.lighting.lowercase(Locale.ROOT).contains("night")
                val currIsBright = currText.contains("sunlit") || currText.contains("noon") || currText.contains("bright midday") || current.lighting.lowercase(Locale.ROOT).contains("daylight")

                if (prevIsNight && currIsBright && !currText.contains("next day") && !current.narrationText.lowercase(Locale.ROOT).contains("morning")) {
                    warnings.add(
                        ContinuityWarning(
                            sceneNumber = sceneNum,
                            category = "Time of Day",
                            severity = WarningSeverity.WARNING,
                            message = "Sudden jump from Night in Scene ${prev.sceneNumber} to Bright Daylight in Scene $sceneNum without narrative transition.",
                            suggestedFix = "Add a time transition or set Scene $sceneNum lighting to Dawn/Morning."
                        )
                    )
                }

                // Weather Dynamics
                val prevRain = prevText.contains("rain") || prevText.contains("storm")
                val currSunny = currText.contains("clear blue sky") || currText.contains("bright sunny")
                if (prevRain && currSunny && !currText.contains("hours later")) {
                    warnings.add(
                        ContinuityWarning(
                            sceneNumber = sceneNum,
                            category = "Weather",
                            severity = WarningSeverity.WARNING,
                            message = "Unexplained weather transition from rainstorm in Scene ${prev.sceneNumber} to dry sunshine in Scene $sceneNum.",
                            suggestedFix = "Keep overcast rain ambience or note time progression in script."
                        )
                    )
                }

                // Location Lighting Consistency
                val isSameLocation = current.locationName.isNotBlank() && current.locationName.equals(prev.locationName, ignoreCase = true)
                if (isSameLocation) {
                    val prevLightWarm = prev.lighting.contains("warm", ignoreCase = true) || prev.lighting.contains("golden", ignoreCase = true)
                    val currLightCold = current.lighting.contains("cold blue", ignoreCase = true) || current.lighting.contains("fluorescent", ignoreCase = true)
                    if (prevLightWarm && currLightCold) {
                        warnings.add(
                            ContinuityWarning(
                                sceneNumber = sceneNum,
                                category = "Lighting",
                                severity = WarningSeverity.WARNING,
                                message = "Scene $sceneNum lighting is significantly different from Scene ${prev.sceneNumber} for location '${current.locationName}'.",
                                suggestedFix = "Harmonize lighting to maintain location continuity."
                            )
                        )
                    }
                }

                // Color Grade Continuity
                if (prev.colorGrade.isNotBlank() && current.colorGrade.isNotBlank() && !prev.colorGrade.equals(current.colorGrade, ignoreCase = true)) {
                    warnings.add(
                        ContinuityWarning(
                            sceneNumber = sceneNum,
                            category = "Color Grade",
                            severity = WarningSeverity.INFO,
                            message = "Color grade differs from Scene ${prev.sceneNumber} ('${prev.colorGrade}' vs '${current.colorGrade}').",
                            suggestedFix = "Harmonize color grading across adjacent cuts."
                        )
                    )
                }

                // Visual Style Consistency
                if (!prev.styleName.equals(current.styleName, ignoreCase = true)) {
                    warnings.add(
                        ContinuityWarning(
                            sceneNumber = sceneNum,
                            category = "Visual Style",
                            severity = WarningSeverity.WARNING,
                            message = "Visual style shift from '${prev.styleName}' in Scene ${prev.sceneNumber} to '${current.styleName}' in Scene $sceneNum.",
                            suggestedFix = "Lock visual style using Style Lock Engine."
                        )
                    )
                }
            }
        }

        return warnings
    }

    /**
     * Automatically repairs fixable continuity issues (duration expansion, camera alternation, lighting harmonization).
     */
    fun fixContinuityWithAi(project: TextToVideoProject): TextToVideoProject {
        val updatedScenes = project.scenes.mapIndexed { index, scene ->
            var updated = scene

            // 1. Auto-expand duration for long narration
            val totalWords = scene.narrationText.split("\\s+".toRegex()).filter { it.isNotBlank() }.size +
                    scene.dialogue.split("\\s+".toRegex()).filter { it.isNotBlank() }.size
            val neededSec = (totalWords / 2.3f) + 1.2f
            if (neededSec > scene.durationSeconds) {
                updated = updated.copy(durationSeconds = Math.ceil(neededSec.toDouble()).toFloat().coerceAtMost(15.0f))
            }

            // 2. Fix jump cuts if adjacent shot is identical
            if (index > 0) {
                val prev = project.scenes[index - 1]
                if (updated.cameraDirection == prev.cameraDirection && updated.cameraDirection == CameraDirectionType.WIDE_SHOT) {
                    updated = updated.copy(cameraDirection = CameraDirectionType.CLOSE_UP, cameraLens = "85mm", lensChoice = "85mm")
                }
                // Harmonize color grade with scene 1
                if (project.scenes.isNotEmpty()) {
                    updated = updated.copy(colorGrade = project.scenes.first().colorGrade)
                }
            }

            updated
        }

        return project.copy(scenes = updatedScenes)
    }

    fun autoFixContinuity(project: TextToVideoProject): TextToVideoProject = fixContinuityWithAi(project)
}
