package com.example.engine

import android.content.Context
import com.example.domain.model.*
import java.io.File

/**
 * VideoQualityChecker:
 * Performs pre-export broadcast quality inspection across 14 vital dimensions:
 * 1. Media validity
 * 2. Black frames
 * 3. Scene gaps
 * 4. Audio clipping
 * 5. LUFS (-14 standard)
 * 6. Caption timing
 * 7. Subtitle overflow
 * 8. Safe zones
 * 9. Aspect ratio
 * 10. Frame rate consistency
 * 11. Resolution consistency
 * 12. Scene continuity
 * 13. Missing assets
 * 14. Duplicate media
 */
class VideoQualityChecker(private val context: Context? = null) {

    fun performFullQualityAudit(project: TextToVideoProject): QualityAuditReport {
        val items = mutableListOf<QualityAuditItem>()

        // 1. Missing Assets (also blocks empty projects)
        val scenesWithMissingVisuals = project.scenes.filter { !it.isVisualReady && it.generatedMediaUri.isBlank() }
        when {
            project.scenes.isEmpty() -> {
                items.add(
                    QualityAuditItem(
                        category = "Missing Assets",
                        status = QualityStatus.ERROR,
                        title = "No Scenes Available for Export",
                        details = "Add and generate at least one scene before exporting.",
                        fixActionDescription = "Create scenes and generate visual assets first."
                    )
                )
            }

            scenesWithMissingVisuals.isEmpty() -> {
                items.add(
                    QualityAuditItem(
                        category = "Missing Assets",
                        status = QualityStatus.PASS,
                        title = "All Scene Media References Present",
                        details = "Every scene has a generated media reference attached."
                    )
                )
            }

            else -> {
                items.add(
                    QualityAuditItem(
                        category = "Missing Assets",
                        status = QualityStatus.ERROR,
                        title = "${scenesWithMissingVisuals.size} Scene(s) Missing Visual Asset",
                        details = "Scenes ${scenesWithMissingVisuals.joinToString { "#${it.sceneNumber}" }} have not completed visual generation.",
                        fixActionDescription = "Run generation for incomplete scenes before export."
                    )
                )
            }
        }

        // 2. Media Validity & Readability (never silently pass unchecked content:// URIs)
        val invalidMediaScenes = mutableListOf<TextToVideoScene>()
        val unverifiedContentScenes = mutableListOf<TextToVideoScene>()
        project.scenes.forEach { scene ->
            val rawUri = scene.generatedMediaUri.trim()
            if (rawUri.isBlank()) return@forEach
            val scheme = android.net.Uri.parse(rawUri).scheme?.lowercase()
            when (scheme) {
                "file", null -> {
                    val path = if (scheme == "file") android.net.Uri.parse(rawUri).path else rawUri
                    val file = if (!path.isNullOrBlank()) File(path) else null
                    if (file == null || !file.exists() || !file.isFile || file.length() <= 0L) {
                        invalidMediaScenes.add(scene)
                    }
                }

                "content" -> {
                    val ctx = context
                    if (ctx == null) {
                        unverifiedContentScenes.add(scene)
                    } else {
                        val canOpen = try {
                            ctx.contentResolver.openInputStream(android.net.Uri.parse(rawUri))?.use { true } ?: false
                        } catch (_: Exception) {
                            false
                        }
                        if (!canOpen) {
                            invalidMediaScenes.add(scene)
                        }
                    }
                }

                else -> {
                    invalidMediaScenes.add(scene)
                }
            }
        }

        when {
            invalidMediaScenes.isNotEmpty() -> {
                items.add(
                    QualityAuditItem(
                        category = "Media Validity",
                        status = QualityStatus.ERROR,
                        title = "${invalidMediaScenes.size} Missing / Unreadable Media File(s)",
                        details = "Scenes ${invalidMediaScenes.joinToString { "#${it.sceneNumber}" }} point to missing, empty, or unreadable media URIs.",
                        fixActionDescription = "Regenerate or relink invalid visual assets."
                    )
                )
            }

            unverifiedContentScenes.isNotEmpty() -> {
                items.add(
                    QualityAuditItem(
                        category = "Media Validity",
                        status = QualityStatus.WARNING,
                        title = "Not Verified: ${unverifiedContentScenes.size} Content URI(s)",
                        details = "Android context was unavailable to probe content:// readability for scenes ${unverifiedContentScenes.joinToString { "#${it.sceneNumber}" }}."
                    )
                )
            }

            project.scenes.isEmpty() -> {
                items.add(
                    QualityAuditItem(
                        category = "Media Validity",
                        status = QualityStatus.WARNING,
                        title = "Not Verified: No Media to Probe",
                        details = "No scene media files exist yet."
                    )
                )
            }

            else -> {
                items.add(
                    QualityAuditItem(
                        category = "Media Validity",
                        status = QualityStatus.PASS,
                        title = "Scene Media Files Accessible",
                        details = "All linked scene files/URIs exist and are readable."
                    )
                )
            }
        }

        // 3. Black Frames Detection (NOT IMPLEMENTED — report honestly)
        items.add(
            QualityAuditItem(
                category = "Black Frames",
                status = QualityStatus.WARNING,
                title = "Not Verified: Black-Frame Scan Unavailable",
                details = "Automated frame luminance decoding is not implemented prior to export. Review the rendered MP4 after export."
            )
        )

        // 4. Scene Gaps
        val hasGaps = project.scenes.isEmpty() || project.scenes.any { it.durationSeconds <= 0f }
        if (!hasGaps) {
            items.add(
                QualityAuditItem(
                    category = "Scene Gaps",
                    status = QualityStatus.PASS,
                    title = "Continuous Timeline (Positive Scene Durations)",
                    details = "All ${project.scenes.size} scenes define positive duration values."
                )
            )
        } else {
            items.add(
                QualityAuditItem(
                    category = "Scene Gaps",
                    status = QualityStatus.ERROR,
                    title = "Invalid Scene Duration Detected",
                    details = if (project.scenes.isEmpty()) "Project contains no scenes." else "One or more scenes have 0s or negative duration, causing timeline dropouts.",
                    fixActionDescription = "Set minimum 2.0s duration on all scenes."
                )
            )
        }

        // 5. Audio Clipping & Peak Limiting (NOT IMPLEMENTED — report honestly)
        items.add(
            QualityAuditItem(
                category = "Audio Clipping",
                status = QualityStatus.WARNING,
                title = "Not Verified: True-Peak Analysis Unavailable",
                details = "StoryForge does not automatically run inter-sample peak limiting or clipping detection on scene audio."
            )
        )

        // 6. LUFS Loudness Compliance (NOT IMPLEMENTED — report honestly)
        items.add(
            QualityAuditItem(
                category = "Loudness (LUFS)",
                status = QualityStatus.WARNING,
                title = "Not Verified: LUFS Metering Unavailable",
                details = "Integrated broadcast loudness (-14 LUFS) is not measured or normalized automatically."
            )
        )

        // 7. Caption Timing & Speech Sync
        val scenesWithVoiceMissing = project.scenes.filter { it.narrationText.isNotBlank() && !it.isVoiceReady && it.generatedVoiceUri.isBlank() }
        if (scenesWithVoiceMissing.isEmpty()) {
            items.add(
                QualityAuditItem(
                    category = "Caption Timing",
                    status = QualityStatus.WARNING,
                    title = "Not Verified: Caption Sync Is Duration-Estimated",
                    details = "Subtitle timings are distributed across scene duration; forced speech-alignment analysis is not executed."
                )
            )
        } else {
            items.add(
                QualityAuditItem(
                    category = "Caption Timing",
                    status = QualityStatus.WARNING,
                    title = "${scenesWithVoiceMissing.size} Scene(s) Missing Speech Track",
                    details = "Scenes ${scenesWithVoiceMissing.joinToString { "#${it.sceneNumber}" }} have text but missing voice audio tracks.",
                    fixActionDescription = "Synthesize missing speech in Voice & Audio tab."
                )
            )
        }

        // 8. Subtitle Overflow
        val longSubtitles = project.scenes.filter { it.narrationText.length > 120 && it.durationSeconds < 4.0f }
        if (longSubtitles.isEmpty()) {
            items.add(
                QualityAuditItem(
                    category = "Subtitle Overflow",
                    status = QualityStatus.PASS,
                    title = "Text Fits Basic Length Heuristic",
                    details = "No short (<4s) scene exceeds 120 narration characters."
                )
            )
        } else {
            items.add(
                QualityAuditItem(
                    category = "Subtitle Overflow",
                    status = QualityStatus.WARNING,
                    title = "Rapid Subtitle Reading Pace",
                    details = "Scenes ${longSubtitles.joinToString { "#${it.sceneNumber}" }} have dense text for short duration.",
                    fixActionDescription = "Increase scene duration or split text."
                )
            )
        }

        // 9. Safe Zones (NOT IMPLEMENTED — report honestly)
        items.add(
            QualityAuditItem(
                category = "Safe Zones",
                status = QualityStatus.WARNING,
                title = "Not Verified: Safe-Zone Check Unavailable",
                details = "Automated subject and caption safe-zone detection is not implemented; verify visually in preview."
            )
        )

        // 10. Aspect Ratio Consistency (NOT VERIFIED until Media3 render)
        items.add(
            QualityAuditItem(
                category = "Aspect Ratio",
                status = QualityStatus.WARNING,
                title = "Not Verified: Target Aspect ${project.aspectRatio.displayName}",
                details = "Actual per-scene aspect ratio conformance is only verified after Media3 composition rendering."
            )
        )

        // 11. Frame Rate Consistency (NOT VERIFIED until Media3 render)
        items.add(
            QualityAuditItem(
                category = "Frame Rate",
                status = QualityStatus.WARNING,
                title = "Not Verified: Target ${project.fps} FPS",
                details = "Device Media3 Transformer output frame rate depends on source clips and hardware codec support."
            )
        )

        // 12. Resolution Consistency (NOT VERIFIED until Media3 render)
        items.add(
            QualityAuditItem(
                category = "Resolution",
                status = QualityStatus.WARNING,
                title = "Not Verified: Target Canvas (${project.resolution})",
                details = "Rendered resolution is verified after MP4 export via VideoAssetValidator."
            )
        )

        // 13. Scene Continuity & Character Lock
        val lockedChars = project.characters.filter { it.isLocked }
        if (lockedChars.isNotEmpty()) {
            items.add(
                QualityAuditItem(
                    category = "Scene Continuity",
                    status = QualityStatus.PASS,
                    title = "Character Identity Lock Active (${lockedChars.size} locked)",
                    details = "Locked characters: ${lockedChars.joinToString { it.name }}. Facial anchors configured in prompts."
                )
            )
        } else {
            items.add(
                QualityAuditItem(
                    category = "Scene Continuity",
                    status = QualityStatus.WARNING,
                    title = "No Characters Locked",
                    details = "No character identity is locked. Characters may exhibit minor visual variations across scenes.",
                    fixActionDescription = "Lock character profiles in Characters tab."
                )
            )
        }

        // 14. Duplicate Media Check
        val uriCounts = project.scenes.mapNotNull { it.generatedMediaUri.takeIf { u -> u.isNotBlank() } }.groupingBy { it }.eachCount()
        val duplicates = uriCounts.filter { it.value > 1 }
        if (duplicates.isEmpty()) {
            items.add(
                QualityAuditItem(
                    category = "Duplicate Media",
                    status = QualityStatus.PASS,
                    title = "Unique Visual Media Per Scene",
                    details = "Zero duplicate scene media URIs detected across cuts."
                )
            )
        } else {
            items.add(
                QualityAuditItem(
                    category = "Duplicate Media",
                    status = QualityStatus.WARNING,
                    title = "${duplicates.size} Duplicate Visual Asset(s) Reused",
                    details = "The same media asset is referenced across multiple scenes.",
                    fixActionDescription = "Regenerate unique footage for duplicate scenes."
                )
            )
        }

        val errors = items.count { it.status == QualityStatus.ERROR }
        val warnings = items.count { it.status == QualityStatus.WARNING }
        val passes = items.count { it.status == QualityStatus.PASS }

        return QualityAuditReport(
            isReadyForExport = errors == 0,
            passCount = passes,
            warningCount = warnings,
            errorCount = errors,
            items = items
        )
    }
}
