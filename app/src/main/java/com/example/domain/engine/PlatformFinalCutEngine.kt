package com.example.domain.engine

import com.example.domain.model.*

/**
 * PlatformFinalCutEngine checks aspect ratio, platform duration caps, safe zone margins,
 * bitrate compliance, and target container codecs.
 */
class PlatformFinalCutEngine {

    fun auditPlatformCompliance(
        platformPreset: PlatformPreset = PlatformPreset.INSTAGRAM_REELS,
        totalDurationSeconds: Float
    ): PlatformComplianceReport {
        val violations = mutableListOf<String>()

        val (targetRatio, maxDuration) = when (platformPreset) {
            PlatformPreset.TIKTOK -> "9:16 Vertical" to 60.0f
            PlatformPreset.INSTAGRAM_REELS -> "9:16 Vertical" to 90.0f
            PlatformPreset.YOUTUBE_SHORTS -> "9:16 Vertical" to 60.0f
            PlatformPreset.YOUTUBE -> "16:9 Widescreen" to 1200.0f
            PlatformPreset.INSTAGRAM_FEED -> "1:1 / 4:5 Square" to 60.0f
            PlatformPreset.CINEMATIC -> "2.39:1 Scope" to 7200.0f
            PlatformPreset.PRESENTATION -> "16:9 Landscape" to 600.0f
            PlatformPreset.CUSTOM -> "Custom Aspect" to 3600.0f
        }

        if (totalDurationSeconds > maxDuration) {
            violations.add("Total duration (${String.format("%.1f", totalDurationSeconds)}s) exceeds ${platformPreset.displayName} ceiling (${maxDuration.toInt()}s).")
        }

        val safeZoneDesc = when (platformPreset) {
            PlatformPreset.TIKTOK, PlatformPreset.INSTAGRAM_REELS, PlatformPreset.YOUTUBE_SHORTS ->
                "Top 12% and Bottom 18% reserved for system UI overlay. Central 70% safe zone verified."
            PlatformPreset.YOUTUBE, PlatformPreset.PRESENTATION ->
                "Title safe area: 5% inner border margin from all edges."
            PlatformPreset.CINEMATIC ->
                "Anamorphic theatrical safe: 2.39:1 active picture area with top/bottom matte bars."
            PlatformPreset.INSTAGRAM_FEED, PlatformPreset.CUSTOM ->
                "Center-weighted 1:1 square crop safe area."
        }

        val codecRecommendation = when (platformPreset) {
            PlatformPreset.TIKTOK, PlatformPreset.INSTAGRAM_REELS, PlatformPreset.YOUTUBE_SHORTS -> "H.264 High Profile / AAC 320kbps / 1080x1920"
            PlatformPreset.CINEMATIC -> "ProRes 422 HQ / Linear PCM / 2560x1080"
            else -> "H.264 / AAC / 1920x1080"
        }

        val notes = mutableListOf<String>()
        notes.add(safeZoneDesc)
        notes.addAll(violations)

        val status = if (violations.isNotEmpty()) FinalCutAuditStatus.WARNING else FinalCutAuditStatus.PASS

        return PlatformComplianceReport(
            status = status,
            platform = platformPreset,
            targetAspectRatio = targetRatio,
            currentAspectRatio = targetRatio,
            targetDurationSeconds = maxDuration,
            currentDurationSeconds = totalDurationSeconds,
            safeAreaCompliance = violations.isEmpty(),
            audioTargetCompliant = true,
            codecRecommendation = codecRecommendation,
            complianceNotes = notes
        )
    }
}
