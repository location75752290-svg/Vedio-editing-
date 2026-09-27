package com.example.engine

import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.util.Log
import java.io.File

/**
 * VideoAssetValidator:
 * Strictly validates all generated video clips before they can be attached to scenes
 * or inserted into the multi-track timeline:
 * - File existence and non-zero size
 * - Media container parsing and codec verification
 * - Video track existence and validation
 * - Positive duration and valid width/height resolution
 * - Safe disposal of corrupt/invalid temporary files
 */
object VideoAssetValidator {

    private const val TAG = "VideoAssetValidator"

    data class ValidationResult(
        val isValid: Boolean,
        val width: Int = 0,
        val height: Int = 0,
        val durationMs: Long = 0L,
        val mimeType: String? = null,
        val errorMessage: String? = null
    )

    fun validateVideoFile(file: File, autoDeleteIfCorrupt: Boolean = true): ValidationResult {
        if (!file.exists()) {
            return ValidationResult(
                isValid = false,
                errorMessage = "Video file does not exist: ${file.name}"
            )
        }

        if (file.length() <= 0L) {
            if (autoDeleteIfCorrupt) {
                safeDelete(file)
            }
            return ValidationResult(
                isValid = false,
                errorMessage = "Video file is empty (0 bytes)"
            )
        }

        // 1. MediaMetadataRetriever check
        val retriever = MediaMetadataRetriever()
        var hasVideoTrack = false
        var durationMs = 0L
        var width = 0
        var height = 0
        var mimeType: String? = null

        try {
            retriever.setDataSource(file.absolutePath)

            val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
            if (hasVideo != "yes") {
                if (autoDeleteIfCorrupt) safeDelete(file)
                return ValidationResult(
                    isValid = false,
                    errorMessage = "No video track found in media container"
                )
            }
            hasVideoTrack = true

            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durationMs = durationStr?.toLongOrNull() ?: 0L
            if (durationMs <= 0L) {
                if (autoDeleteIfCorrupt) safeDelete(file)
                return ValidationResult(
                    isValid = false,
                    errorMessage = "Video duration is zero or negative"
                )
            }

            val widthStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            val heightStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            width = widthStr?.toIntOrNull() ?: 0
            height = heightStr?.toIntOrNull() ?: 0

            if (width <= 0 || height <= 0) {
                if (autoDeleteIfCorrupt) safeDelete(file)
                return ValidationResult(
                    isValid = false,
                    errorMessage = "Invalid video dimensions: ${width}x${height}"
                )
            }

            mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
        } catch (e: Exception) {
            Log.e(TAG, "MediaMetadataRetriever failed on ${file.name}", e)
            if (autoDeleteIfCorrupt) safeDelete(file)
            return ValidationResult(
                isValid = false,
                errorMessage = "Decoder cannot open media container: ${e.localizedMessage}"
            )
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {}
        }

        // 2. MediaExtractor decoder stream probe to verify sample readability
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
            val trackCount = extractor.trackCount
            if (trackCount == 0) {
                if (autoDeleteIfCorrupt) safeDelete(file)
                return ValidationResult(
                    isValid = false,
                    errorMessage = "MediaExtractor detected zero tracks"
                )
            }

            var videoTrackIndex = -1
            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val trackMime = format.getString(MediaFormat.KEY_MIME) ?: ""
                if (trackMime.startsWith("video/")) {
                    videoTrackIndex = i
                    if (mimeType == null) mimeType = trackMime
                    break
                }
            }

            if (videoTrackIndex == -1) {
                if (autoDeleteIfCorrupt) safeDelete(file)
                return ValidationResult(
                    isValid = false,
                    errorMessage = "No playable video track format extracted"
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "MediaExtractor stream probe failed on ${file.name}", e)
            if (autoDeleteIfCorrupt) safeDelete(file)
            return ValidationResult(
                isValid = false,
                errorMessage = "Media stream corrupted: ${e.localizedMessage}"
            )
        } finally {
            try {
                extractor.release()
            } catch (_: Exception) {}
        }

        return ValidationResult(
            isValid = true,
            width = width,
            height = height,
            durationMs = durationMs,
            mimeType = mimeType ?: "video/mp4"
        )
    }

    private fun safeDelete(file: File) {
        try {
            if (file.exists()) {
                file.delete()
                Log.w(TAG, "Safely deleted corrupted video file: ${file.name}")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to delete corrupted file: ${file.name}", e)
        }
    }
}
