package com.example.engine

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.domain.model.ExportRecord
import java.io.File
import java.util.Locale

data class TimelineExportClipSpec(
    val id: String,
    val title: String,
    val mediaUri: String,
    val durationSeconds: Float
)

data class TimelineExportValidation(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val validClips: List<TimelineExportClipSpec> = emptyList()
)

/**
 * Validates that a timeline has at least one video clip and every video clip references a real
 * readable local file or content URI before attempting Media3 export.
 */
fun validateTimelineExportClips(
    clips: List<TimelineExportClipSpec>,
    context: Context? = null
): TimelineExportValidation {
    if (clips.isEmpty()) {
        return TimelineExportValidation(
            isValid = false,
            errorMessage = "Export blocked: timeline has no video clips."
        )
    }

    val invalidTitles = mutableListOf<String>()
    val valid = mutableListOf<TimelineExportClipSpec>()

    for (clip in clips) {
        val raw = clip.mediaUri.trim()
        if (raw.isBlank()) {
            invalidTitles.add(clip.title)
            continue
        }
        val parsed = Uri.parse(raw)
        val scheme = parsed.scheme?.lowercase(Locale.US)
        val readable = when (scheme) {
            "file", null -> {
                val path = if (scheme == "file") parsed.path else raw
                !path.isNullOrBlank() && File(path).let { it.exists() && it.isFile && it.length() > 0L }
            }

            "content" -> {
                if (context == null) {
                    true
                } else {
                    try {
                        context.contentResolver.openInputStream(parsed)?.use { true } ?: false
                    } catch (_: Exception) {
                        false
                    }
                }
            }

            else -> false
        }

        if (readable) {
            valid.add(clip)
        } else {
            invalidTitles.add(clip.title)
        }
    }

    if (invalidTitles.isNotEmpty()) {
        return TimelineExportValidation(
            isValid = false,
            errorMessage = "Export blocked: ${invalidTitles.size} clip(s) do not have accessible source video files (${invalidTitles.joinToString()}). Open a real video in the Video Editor to render with Media3 Transformer."
        )
    }

    return TimelineExportValidation(isValid = true, validClips = valid)
}

/**
 * Resolves a shareable [Uri] from an [ExportRecord].
 * Returns null if the URI is missing or points to a non-existent local file.
 */
fun resolveShareableExportUri(record: ExportRecord): Uri? {
    val raw = record.fileUri.trim()
    if (raw.isBlank()) return null
    val parsed = Uri.parse(raw)
    val scheme = parsed.scheme?.lowercase(Locale.US)
    return when (scheme) {
        "content" -> parsed
        "file" -> {
            val path = parsed.path ?: return null
            val f = File(path)
            if (f.exists() && f.isFile && f.length() > 0L) parsed else null
        }

        null -> {
            val f = File(raw)
            if (f.exists() && f.isFile && f.length() > 0L) Uri.fromFile(f) else null
        }

        else -> null
    }
}

/**
 * Builds an Android ACTION_SEND intent that actually attaches the exported MP4 via
 * [Intent.EXTRA_STREAM] with [Intent.FLAG_GRANT_READ_URI_PERMISSION].
 * Returns null if no valid video [Uri] is available so the UI never shares an empty payload.
 */
fun buildVideoShareIntent(
    record: ExportRecord,
    shareUri: Uri? = resolveShareableExportUri(record),
    targetPackage: String? = record.platform.packageName
): Intent? {
    val resolvedUri = shareUri ?: return null
    return Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, resolvedUri)
        putExtra(Intent.EXTRA_SUBJECT, record.title)
        putExtra(
            Intent.EXTRA_TEXT,
            "Created with StoryForge Video Editor #StoryForge #${record.platform.id}"
        )
        clipData = ClipData.newRawUri(record.title, resolvedUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (!targetPackage.isNullOrBlank()) {
            setPackage(targetPackage)
        }
    }
}
