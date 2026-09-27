package com.example.domain.engine

import com.example.domain.model.*

/**
 * ProductionTimelineAssembler converts approved production shots and takes into
 * the standard VisionCut multi-track timeline format (VisionCutProjectData).
 */
class ProductionTimelineAssembler {

    /**
     * Assembles approved shots into the core VisionCutProjectData timeline.
     */
    fun assembleTimeline(
        projectId: String,
        projectName: String,
        shots: List<ProductionShot>,
        takes: Map<String, ProductionTake> = emptyMap(),
        plan: DirectorStoryboardPlan? = null
    ): VisionCutProjectData {
        val approvedShots = shots.filter { it.status == ProductionShotStatus.APPROVED || it.approvedTakeId != null }
        val targetShots = if (approvedShots.isNotEmpty()) approvedShots else shots

        var currentTimelineMs = 0L
        val cuts = mutableListOf<ProjectCutItem>()
        val captions = mutableListOf<ProjectCaptionItem>()
        val textOverlays = mutableListOf<ProjectTextOverlay>()

        targetShots.forEachIndexed { index, shot ->
            val shotDurationMs = (shot.durationSeconds * 1000).toLong()
            val startMs = currentTimelineMs
            val endMs = startMs + shotDurationMs

            // 1. Primary Cut Item
            cuts.add(
                ProjectCutItem(
                    id = shot.shotId,
                    startMs = startMs,
                    endMs = endMs,
                    label = "Scene ${shot.sceneNumber} • Shot ${shot.shotNumber} (${shot.shotType.displayName})"
                )
            )

            // 2. Text Overlay / Scene Title for first shot in each scene
            if (shot.shotNumber == 1) {
                textOverlays.add(
                    ProjectTextOverlay(
                        id = "text_${shot.sceneId}",
                        text = "SCENE ${shot.sceneNumber}",
                        startMs = startMs,
                        endMs = (startMs + 1500).coerceAtMost(endMs),
                        positionX = 0.5f,
                        positionY = 0.15f,
                        colorHex = "#00E5FF",
                        fontSizeSp = 18f,
                        fontName = "Bold"
                    )
                )
            }

            // 3. Dialogue / Narrative Captions
            if (shot.visualPrompt.isNotBlank()) {
                val captionText = if (shot.visualPrompt.length > 50) shot.visualPrompt.take(47) + "..." else shot.visualPrompt
                captions.add(
                    ProjectCaptionItem(
                        id = "cap_${shot.shotId}",
                        startMs = startMs + 200,
                        endMs = endMs - 200,
                        text = captionText,
                        words = listOf(
                            ProjectCaptionWord(captionText, startMs + 200, endMs - 200)
                        )
                    )
                )
            }

            currentTimelineMs = endMs
        }

        val totalDurationSeconds = (currentTimelineMs / 1000f).coerceAtLeast(1f)

        // 4. Multi-Track Background Music
        val musicTracks = listOf(
            ProjectMusicTrack(
                id = "music_master_$projectId",
                title = "Cinematic Ambient Beat (118 BPM)",
                uri = "",
                startMs = 0L,
                durationMs = currentTimelineMs,
                volume = 0.65f
            )
        )

        val now = System.currentTimeMillis()
        return VisionCutProjectData(
            id = projectId,
            name = projectName,
            createdTimeMs = now,
            lastModifiedMs = now,
            videoUri = "",
            videoName = projectName,
            videoDurationMs = currentTimelineMs,
            projectDuration = totalDurationSeconds,
            cuts = cuts,
            text = textOverlays,
            captions = captions,
            music = musicTracks
        )
    }
}
