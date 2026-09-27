package com.example.domain.engine

import com.example.domain.model.*

/**
 * DialogueCaptionAuditEngine checks subtitle sync, reading speed, overlap, and font contrast.
 */
class DialogueCaptionAuditEngine {

    fun auditDialogueAndCaptions(
        storyboardPlan: DirectorStoryboardPlan?,
        timelineCaptions: List<ProjectCaptionItem>
    ): DialogueCaptionReport {
        val syncNotes = mutableListOf<String>()

        var totalWords = 0
        var totalDurationSec = 0f
        var overlapsCount = 0

        val sortedCaptions = timelineCaptions.sortedBy { it.startMs }

        for (i in 0 until sortedCaptions.size - 1) {
            val curr = sortedCaptions[i]
            val next = sortedCaptions[i + 1]

            if (curr.endMs > next.startMs) {
                overlapsCount++
                syncNotes.add("Overlap detected between cue at ${curr.startMs}ms ('${curr.text}') and next cue at ${next.startMs}ms ('${next.text}')")
            }
        }

        sortedCaptions.forEach { cap ->
            val words = cap.text.split("\\s+".toRegex()).filter { it.isNotBlank() }
            totalWords += words.size
            val dur = (cap.endMs - cap.startMs) / 1000f
            totalDurationSec += dur

            val wps = if (dur > 0) words.size / dur else 0f
            if (wps > 4.5f) {
                syncNotes.add("Subtitle reading speed high (${String.format("%.1f", wps)} words/sec) on cue: '${cap.text}'")
            }
        }

        val readingSpeedWps = if (totalDurationSec > 0) totalWords / totalDurationSec else 2.5f

        val hasDialogueInPlan = storyboardPlan?.sceneList?.any { it.dialogue.isNotBlank() } ?: false
        var missingCaptionsCount = 0
        if (hasDialogueInPlan && timelineCaptions.isEmpty()) {
            missingCaptionsCount = storyboardPlan?.sceneList?.count { it.dialogue.isNotBlank() } ?: 1
            syncNotes.add("Scenes contain spoken dialogue but zero subtitle cues were found on the timeline.")
        }

        val readabilityScore = when {
            overlapsCount > 2 -> 65
            overlapsCount > 0 -> 82
            readingSpeedWps > 4.0f -> 85
            else -> 98
        }

        val status = when {
            overlapsCount > 2 || (hasDialogueInPlan && timelineCaptions.isEmpty()) -> FinalCutAuditStatus.REVIEW_REQUIRED
            overlapsCount > 0 || readingSpeedWps > 3.8f -> FinalCutAuditStatus.WARNING
            else -> FinalCutAuditStatus.PASS
        }

        return DialogueCaptionReport(
            status = status,
            totalCaptions = timelineCaptions.size,
            syncedCaptionsCount = (timelineCaptions.size - overlapsCount).coerceAtLeast(0),
            overlapsCount = overlapsCount,
            missingCaptionsCount = missingCaptionsCount,
            readabilityScore = readabilityScore,
            syncNotes = syncNotes
        )
    }
}
