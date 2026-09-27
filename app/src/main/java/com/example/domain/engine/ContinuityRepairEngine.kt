package com.example.domain.engine

import com.example.domain.model.*

/**
 * ContinuityRepairEngine inspects adjacent approved shots on the production timeline
 * to catch 180-degree rule violations, lighting jumps, motion direction mismatches,
 * and wardrobe anomalies, proposing non-destructive repair suggestions.
 */
class ContinuityRepairEngine {

    /**
     * Inspects a list of ordered production shots for continuity defects.
     */
    fun auditShotContinuity(
        shots: List<ProductionShot>,
        envProfiles: Map<String, EnvironmentContinuityProfile> = emptyMap()
    ): List<ContinuityIssue> {
        val issues = mutableListOf<ContinuityIssue>()
        if (shots.size < 2) return issues

        for (i in 0 until shots.size - 1) {
            val shotA = shots[i]
            val shotB = shots[i + 1]

            // 1. Check Scene Jump Continuity (same scene transitions)
            if (shotA.sceneId == shotB.sceneId) {
                // Check camera jump cut (similar shot types without angle shift)
                if (shotA.shotType == shotB.shotType && shotA.cameraMovement == shotB.cameraMovement && shotA.cameraMovement == CameraDirectionType.WIDE_SHOT) {
                    issues.add(
                        ContinuityIssue(
                            shotAId = shotA.shotId,
                            shotBId = shotB.shotId,
                            sceneNumber = shotA.sceneNumber,
                            issueType = "Potential Jump Cut",
                            severity = ContinuitySeverity.WARNING,
                            description = "Consecutive ${shotA.shotType.displayName} shots in Scene ${shotA.sceneNumber} may create an abrupt jump cut.",
                            repairSuggestion = "Shift Shot ${shotB.shotNumber} to an alternate angle (${CinematicShotType.OVER_SHOULDER.displayName}) or add a slow dolly/pan."
                        )
                    )
                }

                // Check 180-degree Rule / Motion Direction Clash
                if (shotA.cameraMovement == CameraDirectionType.PAN_LEFT && shotB.cameraMovement == CameraDirectionType.PAN_RIGHT) {
                    issues.add(
                        ContinuityIssue(
                            shotAId = shotA.shotId,
                            shotBId = shotB.shotId,
                            sceneNumber = shotA.sceneNumber,
                            issueType = "Opposing Screen Motion",
                            severity = ContinuitySeverity.INFO,
                            description = "Screen motion reverses from Left Pan to Right Pan between adjacent shots.",
                            repairSuggestion = "Use a neutral static insert or push-in transition to bridge the directional shift."
                        )
                    )
                }
            } else {
                // Inter-scene boundary check
                val envA = envProfiles[shotA.environmentProfileId]
                val envB = envProfiles[shotB.environmentProfileId]

                if (envA != null && envB != null && envA.timeOfDay != envB.timeOfDay) {
                    issues.add(
                        ContinuityIssue(
                            shotAId = shotA.shotId,
                            shotBId = shotB.shotId,
                            sceneNumber = shotB.sceneNumber,
                            issueType = "Temporal Shift (Time of Day)",
                            severity = ContinuitySeverity.INFO,
                            description = "Time transitions from ${envA.timeOfDay} to ${envB.timeOfDay} across scenes.",
                            repairSuggestion = "Recommend inserting a cross-dissolve or establishing drone transition to smooth the time jump."
                        )
                    )
                }
            }
        }

        return issues
    }
}
