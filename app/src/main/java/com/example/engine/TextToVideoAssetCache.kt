package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.domain.model.MediaSourceType
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

/**
 * Represents a concrete generated scene asset in the local cache
 */
data class SceneAsset(
    val assetId: String,
    val projectId: String,
    val sessionId: String = "",
    val sceneId: String,
    val file: File,
    val mediaSourceType: MediaSourceType,
    val provider: String,
    val engine: String,
    val durationSeconds: Float = 4.0f,
    val isValid: Boolean = true
)

/**
 * TextToVideoAssetCache:
 * Manages persistent local disk cache for all AI-generated assets:
 * - High-resolution scene frame visuals (.png / .webp)
 * - Video clips (.mp4)
 * - Synthesized voiceover narration audio (.wav / .mp3)
 * - Thumbnails (.jpg)
 * - SceneAsset metadata and job IDs
 */
class TextToVideoAssetCache(private val context: Context) {

    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    private val baseCacheDir: File
        get() = File(context.filesDir, "ttv_cache").apply { if (!exists()) mkdirs() }

    fun getProjectDir(projectId: String): File {
        val dir = File(baseCacheDir, projectId)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    /**
     * Cache an AI-generated image frame
     */
    fun saveSceneImage(projectId: String, sceneId: String, bitmap: Bitmap): File {
        val file = File(getProjectDir(projectId), "scene_${sceneId}_visual.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        return file
    }

    /**
     * Cache a video file (copied from source or stream)
     */
    fun saveSceneVideo(projectId: String, sceneId: String, sourceFile: File): File {
        val targetFile = File(getProjectDir(projectId), "scene_${sceneId}_clip.mp4")
        if (sourceFile.absolutePath != targetFile.absolutePath) {
            sourceFile.copyTo(targetFile, overwrite = true)
        }
        return targetFile
    }

    /**
     * Cache voice narration audio data
     */
    fun saveSceneVoice(projectId: String, sceneId: String, audioData: ByteArray): File {
        val file = File(getProjectDir(projectId), "scene_${sceneId}_voice.wav")
        FileOutputStream(file).use { out ->
            out.write(audioData)
        }
        return file
    }

    fun getSceneVoiceFile(projectId: String, sceneId: String): File {
        return File(getProjectDir(projectId), "scene_${sceneId}_voice.wav")
    }

    fun getSceneVideoFile(projectId: String, sceneId: String): File {
        return File(getProjectDir(projectId), "scene_${sceneId}_clip.mp4")
    }

    fun getSceneImageFile(projectId: String, sceneId: String): File {
        return File(getProjectDir(projectId), "scene_${sceneId}_visual.png")
    }

    /**
     * Save thumbnail
     */
    fun saveSceneThumbnail(projectId: String, sceneId: String, bitmap: Bitmap): File {
        val file = File(getProjectDir(projectId), "scene_${sceneId}_thumb.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        }
        return file
    }

    /**
     * Persists generation session metadata to disk for seamless restart recovery
     */
    fun saveSessionMetadata(session: TextToVideoGenerationSession) {
        try {
            val file = File(getProjectDir(session.projectId), "session_metadata.json")
            val json = gson.toJson(session)
            file.writeText(json)
        } catch (e: Exception) {
            Log.w(TAG, "Error saving session metadata", e)
        }
    }

    /**
     * Loads saved session metadata from disk if available
     */
    fun loadSessionMetadata(projectId: String): TextToVideoGenerationSession? {
        return try {
            val file = File(getProjectDir(projectId), "session_metadata.json")
            if (file.exists()) {
                val json = file.readText()
                gson.fromJson(json, TextToVideoGenerationSession::class.java)
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error loading session metadata for $projectId", e)
            null
        }
    }

    /**
     * Persists scene asset metadata
     */
    fun saveSceneAssetMetadata(asset: SceneAsset) {
        try {
            val file = File(getProjectDir(asset.projectId), "scene_${asset.sceneId}_asset_meta.json")
            file.writeText(gson.toJson(asset))
        } catch (e: Exception) {
            Log.w(TAG, "Error saving scene asset metadata", e)
        }
    }

    /**
     * Loads the actual SceneAsset for the given projectId, sessionId, sceneId, assetId
     */
    fun getSceneAsset(
        projectId: String,
        sessionId: String = "",
        sceneId: String,
        assetId: String? = null
    ): SceneAsset? {
        val projectDir = getProjectDir(projectId)
        val metaFile = File(projectDir, "scene_${sceneId}_asset_meta.json")
        if (metaFile.exists()) {
            try {
                val asset = gson.fromJson(metaFile.readText(), SceneAsset::class.java)
                if (asset.file.exists() && asset.file.length() > 1000) {
                    return asset
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed reading scene asset metadata: ${e.localizedMessage}")
            }
        }

        // Check if video file exists
        val videoFile = getSceneVideoFile(projectId, sceneId)
        if (videoFile.exists() && videoFile.length() > 5000) {
            return SceneAsset(
                assetId = assetId ?: "asset_${sceneId}_video",
                projectId = projectId,
                sessionId = sessionId,
                sceneId = sceneId,
                file = videoFile,
                mediaSourceType = MediaSourceType.AI_IMAGE_MOTION,
                provider = "VisionCut 2.5D Motion Engine (Ken Burns)",
                engine = "Spatial3DDepthEngine + Cinematic Camera",
                durationSeconds = 4.0f,
                isValid = true
            )
        }

        // Check image file
        val imageFile = getSceneImageFile(projectId, sceneId)
        if (imageFile.exists() && imageFile.length() > 2000) {
            return SceneAsset(
                assetId = assetId ?: "asset_${sceneId}_image",
                projectId = projectId,
                sessionId = sessionId,
                sceneId = sceneId,
                file = imageFile,
                mediaSourceType = MediaSourceType.AI_IMAGE_MOTION,
                provider = "Imagen 3 / VisionCut Pro AI",
                engine = "Keyframe Synthesizer",
                durationSeconds = 4.0f,
                isValid = true
            )
        }

        return null
    }

    /**
     * Checks if a scene has cached visual or video media
     */
    fun hasMediaForScene(projectId: String, sceneId: String): Boolean {
        val video = getSceneVideoFile(projectId, sceneId)
        if (video.exists() && video.length() > 5000) return true
        val image = getSceneImageFile(projectId, sceneId)
        return image.exists() && image.length() > 2000
    }

    /**
     * Cleans up project cache directory
     */
    fun deleteProjectCache(projectId: String) {
        try {
            getProjectDir(projectId).deleteRecursively()
        } catch (e: Exception) {
            Log.w(TAG, "Error deleting project cache $projectId", e)
        }
    }

    companion object {
        private const val TAG = "TextToVideoAssetCache"
    }
}
