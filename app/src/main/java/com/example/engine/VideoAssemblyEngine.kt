package com.example.engine

import android.content.Context
import android.net.Uri
import com.example.domain.model.ProjectCaptionItem
import com.example.domain.model.ProjectCaptionWord
import com.example.domain.model.ProjectCropConfig
import com.example.domain.model.ProjectCutItem
import com.example.domain.model.ProjectFilterConfig
import com.example.domain.model.ProjectKeyframeItem
import com.example.domain.model.ProjectTextOverlay
import com.example.domain.model.TextToVideoProject
import com.example.domain.model.TtvAspectRatio
import com.example.domain.model.VisionCutProjectData
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

data class AssembledSceneMedia(
    val sceneNumber: Int,
    val id: String,
    val visualUri: String,
    val voiceUri: String,
    val durationMs: Long,
    val isStillImage: Boolean
)

data class MultiSceneValidationResult(
    val isValid: Boolean,
    val scenes: List<AssembledSceneMedia> = emptyList(),
    val missingSceneNumbers: List<Int> = emptyList(),
    val errorMessage: String? = null
)

/**
 * VideoAssemblyEngine:
 * Compiles multi-scene visuals, voice narration tracks, captions, and camera keyframes
 * into VisionCutProjectData and provides validated multi-scene Media3 Composition export
 * without silently dropping scenes 2..N or fabricating progress delays.
 */
class VideoAssemblyEngine(private val context: Context) {

    private val gson = Gson()

    /**
     * Validates ALL scenes in exact storyboard order (1..N) before multi-scene export.
     * Rejects empty projects and any scene whose media URI is missing, blank, or unreadable.
     */
    fun validateMultiSceneProject(
        ttvProject: TextToVideoProject,
        checkContentResolver: Boolean = true
    ): MultiSceneValidationResult {
        if (ttvProject.scenes.isEmpty()) {
            return MultiSceneValidationResult(
                isValid = false,
                errorMessage = "Cannot assemble video: project has no scenes."
            )
        }

        val orderedScenes = ttvProject.scenes.sortedBy { it.sceneNumber }
        val assembled = mutableListOf<AssembledSceneMedia>()
        val missing = mutableListOf<Int>()

        for (scene in orderedScenes) {
            val rawVisual = scene.generatedMediaUri.trim()
            val validVisual = isReadableLocalMediaUri(rawVisual, checkContentResolver)
            if (!validVisual || scene.durationSeconds <= 0f) {
                missing.add(scene.sceneNumber)
                continue
            }

            val rawVoice = scene.generatedVoiceUri.trim()
            val validVoice = if (rawVoice.isNotBlank() && isReadableLocalMediaUri(rawVoice, checkContentResolver)) {
                rawVoice
            } else {
                ""
            }

            val durationMs = (scene.durationSeconds * 1000L).toLong().coerceAtLeast(500L)
            val lower = rawVisual.lowercase(Locale.US)
            val isStill = lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp")

            assembled.add(
                AssembledSceneMedia(
                    sceneNumber = scene.sceneNumber,
                    id = scene.id,
                    visualUri = rawVisual,
                    voiceUri = validVoice,
                    durationMs = durationMs,
                    isStillImage = isStill
                )
            )
        }

        if (missing.isNotEmpty()) {
            return MultiSceneValidationResult(
                isValid = false,
                scenes = assembled,
                missingSceneNumbers = missing,
                errorMessage = "Cannot export multi-scene video: scene(s) ${missing.joinToString()} are missing readable media or have invalid duration."
            )
        }

        return MultiSceneValidationResult(
            isValid = true,
            scenes = assembled
        )
    }

    /**
     * Renders ALL validated scenes (1..N) in sequence using Media3 1.5.1 Composition / Transformer,
     * validates the resulting MP4 with [VideoAssetValidator], and saves to Gallery via [saveVideoToMediaStore].
     */
    suspend fun exportMultiSceneToGallery(
        ttvProject: TextToVideoProject,
        onProgress: (percent: Int, message: String) -> Unit = { _, _ -> }
    ): VideoEditorExportOutcome = withContext(Dispatchers.Main) {
        val validation = validateMultiSceneProject(ttvProject)
        if (!validation.isValid) {
            return@withContext VideoEditorExportOutcome.Failed(
                message = validation.errorMessage ?: "Multi-scene assembly validation failed.",
                errorCode = GalleryExportError.MISSING_SOURCE_URI
            )
        }

        val safeTitle = sanitizeExportFileToken(ttvProject.title, fallback = "StoryForge_TTV")
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val tempOutputFile = File(exportDir, "TTV_${safeTitle}_${System.currentTimeMillis()}.mp4")
        val displayName = "StoryForge_${safeTitle}_${System.currentTimeMillis()}.mp4"

        VideoEditorExportCoordinator.runValidatedExport(
            tempOutputFile = tempOutputFile,
            displayName = displayName,
            startRender = { outputFile, callback ->
                val visualItems = validation.scenes.map { scene ->
                    val mediaItemBuilder = androidx.media3.common.MediaItem.Builder()
                        .setUri(Uri.parse(scene.visualUri))
                    if (scene.isStillImage) {
                        mediaItemBuilder.setImageDurationMs(scene.durationMs)
                    }
                    androidx.media3.transformer.EditedMediaItem.Builder(mediaItemBuilder.build()).build()
                }
                val sequences = mutableListOf(
                    androidx.media3.transformer.EditedMediaItemSequence(visualItems)
                )

                val narrationScenes = validation.scenes.filter { it.voiceUri.isNotBlank() }
                if (narrationScenes.size == validation.scenes.size) {
                    val audioItems = narrationScenes.map { scene ->
                        val audioMediaItem = androidx.media3.common.MediaItem.Builder()
                            .setUri(Uri.parse(scene.voiceUri))
                            .build()
                        androidx.media3.transformer.EditedMediaItem.Builder(audioMediaItem)
                            .setRemoveVideo(true)
                            .build()
                    }
                    sequences.add(androidx.media3.transformer.EditedMediaItemSequence(audioItems))
                }

                val composition = androidx.media3.transformer.Composition.Builder(sequences).build()
                val transformer = androidx.media3.transformer.Transformer.Builder(context)
                    .addListener(object : androidx.media3.transformer.Transformer.Listener {
                        override fun onCompleted(
                            composition: androidx.media3.transformer.Composition,
                            exportResult: androidx.media3.transformer.ExportResult
                        ) {
                            callback.onCompleted()
                        }

                        override fun onError(
                            composition: androidx.media3.transformer.Composition,
                            exportResult: androidx.media3.transformer.ExportResult,
                            exportException: androidx.media3.transformer.ExportException
                        ) {
                            callback.onError(
                                exportException.localizedMessage ?: "Multi-scene Media3 render failed.",
                                exportException
                            )
                        }
                    })
                    .build()

                transformer.start(composition, outputFile.absolutePath)
                object : ExportRenderSession {
                    override fun cancel() {
                        transformer.cancel()
                    }
                }
            },
            saveToGallery = { renderedFile ->
                saveVideoToMediaStore(context, renderedFile, ttvProject.title)
            },
            onStageChanged = onProgress
        )
    }

    /**
     * Assembles a TextToVideoProject into native VisionCutProjectData (preserving all scenes 1..N).
     */
    suspend fun assembleVideoProject(
        ttvProject: TextToVideoProject,
        onProgress: (step: String, percent: Int) -> Unit = { _, _ -> }
    ): VisionCutProjectData = withContext(Dispatchers.Default) {
        onProgress("Indexing timeline video tracks & scene durations...", 25)

        var currentTimelineOffsetMs = 0L
        val cutItems = mutableListOf<ProjectCutItem>()
        val captions = mutableListOf<ProjectCaptionItem>()
        val textOverlays = mutableListOf<ProjectTextOverlay>()
        val keyframes = mutableListOf<ProjectKeyframeItem>()
        val orderedScenes = ttvProject.scenes.sortedBy { it.sceneNumber }

        onProgress("Synchronizing voice narration and duration-estimated subtitles...", 60)

        orderedScenes.forEachIndexed { index, scene ->
            val sceneDurationMs = (scene.durationSeconds * 1000L).toLong().coerceAtLeast(0L)
            val startMs = currentTimelineOffsetMs
            val endMs = currentTimelineOffsetMs + sceneDurationMs

            // 1. Video Clip Cut Item
            cutItems.add(
                ProjectCutItem(
                    id = scene.id,
                    startMs = startMs,
                    endMs = endMs,
                    label = "Scene ${scene.sceneNumber}: ${scene.cameraDirection.displayName}"
                )
            )

            // 2. Subtitle / Narration Caption Item
            if (scene.narrationText.isNotBlank() && sceneDurationMs > 0L) {
                val words = scene.narrationText.split(" ").filter { it.isNotBlank() }
                val wordDurationMs = if (words.isNotEmpty()) sceneDurationMs / words.size else sceneDurationMs
                val captionWords = words.mapIndexed { wIndex, w ->
                    ProjectCaptionWord(
                        word = w,
                        startMs = startMs + (wIndex * wordDurationMs),
                        endMs = startMs + ((wIndex + 1) * wordDurationMs)
                    )
                }

                captions.add(
                    ProjectCaptionItem(
                        id = UUID.randomUUID().toString(),
                        startMs = startMs + minOf(100L, sceneDurationMs / 4),
                        endMs = (endMs - minOf(100L, sceneDurationMs / 4)).coerceAtLeast(startMs),
                        text = scene.narrationText,
                        words = captionWords
                    )
                )
            }

            // 3. Scene Title Overlay
            if (index == 0 && ttvProject.title.isNotBlank()) {
                textOverlays.add(
                    ProjectTextOverlay(
                        id = UUID.randomUUID().toString(),
                        text = ttvProject.title,
                        startMs = 0L,
                        endMs = minOf(3000L, sceneDurationMs.coerceAtLeast(1000L)),
                        positionX = 0.5f,
                        positionY = 0.25f,
                        colorHex = "#00E5FF",
                        fontSizeSp = 28f,
                        fontName = "Cinematic Bold"
                    )
                )
            }

            // 4. Camera Keyframe Parallax
            keyframes.add(
                ProjectKeyframeItem(
                    timeMs = startMs,
                    scale = 1.0f,
                    translateX = 0f,
                    translateY = 0f
                )
            )
            keyframes.add(
                ProjectKeyframeItem(
                    timeMs = endMs,
                    scale = 1.08f,
                    translateX = 0.02f,
                    translateY = 0.01f
                )
            )

            currentTimelineOffsetMs += sceneDurationMs
        }

        val totalProjectDurationSec = (currentTimelineOffsetMs / 1000f).coerceAtLeast(1f)
        val primaryVoiceUri = orderedScenes.firstOrNull { it.generatedVoiceUri.isNotBlank() }?.generatedVoiceUri ?: ""
        val verifiedScoreUri = resolveVerifiedOptionalAudioUri(context)

        // 5. Native VisionCut Project Data
        val finalProject = VisionCutProjectData(
            id = ttvProject.id,
            name = ttvProject.title,
            createdTimeMs = ttvProject.createdAt,
            lastModifiedMs = System.currentTimeMillis(),
            videoUri = orderedScenes.firstOrNull()?.generatedMediaUri ?: "",
            videoName = "${ttvProject.title}.mp4",
            videoDurationMs = currentTimelineOffsetMs,
            projectDuration = totalProjectDurationSec,
            playheadPositionMs = 0L,
            musicUri = verifiedScoreUri.ifBlank { primaryVoiceUri },
            cuts = cutItems,
            crop = ProjectCropConfig(
                ratio = when (ttvProject.aspectRatio) {
                    TtvAspectRatio.PORTRAIT_9_16 -> "9:16"
                    TtvAspectRatio.LANDSCAPE_16_9 -> "16:9"
                    TtvAspectRatio.SQUARE_1_1 -> "1:1"
                    TtvAspectRatio.PORTRAIT_4_5 -> "4:5"
                    TtvAspectRatio.CINEMASCOPE_2_39 -> "2.39:1"
                }
            ),
            speed = 1.0f,
            filters = ProjectFilterConfig(
                filterName = ttvProject.visualStyle.displayName,
                intensity = 1.0f
            ),
            text = textOverlays,
            keyframes = keyframes,
            captions = captions
        )

        onProgress("Multi-track timeline assembly finalized (${orderedScenes.size} scene(s))!", 100)
        finalProject
    }

    private fun isReadableLocalMediaUri(rawUri: String, checkContentResolver: Boolean): Boolean {
        if (rawUri.isBlank()) return false
        val parsed = Uri.parse(rawUri)
        val scheme = parsed.scheme?.lowercase(Locale.US)
        return when (scheme) {
            "file", null -> {
                val path = if (scheme == "file") parsed.path else rawUri
                !path.isNullOrBlank() && File(path).let { it.exists() && it.isFile && it.length() > 0L }
            }

            "content" -> {
                if (!checkContentResolver) return true
                try {
                    context.contentResolver.openInputStream(parsed)?.use { true } ?: false
                } catch (_: Exception) {
                    false
                }
            }

            else -> false
        }
    }

    /**
     * Checks whether the optional bundled background score raw resource actually exists and is readable.
     * Never fabricates resource URIs or substitutes unrelated audio when missing.
     */
    internal fun resolveVerifiedOptionalAudioUri(targetContext: Context = context): String {
        val resId = targetContext.resources.getIdentifier(
            OPTIONAL_SCORE_RAW_NAME,
            "raw",
            targetContext.packageName
        )
        if (resId == 0) return ""
        val candidateUri = "android.resource://${targetContext.packageName}/$resId"
        return try {
            val afd = targetContext.resources.openRawResourceFd(resId)
            if (afd != null) {
                afd.close()
                candidateUri
            } else {
                ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    companion object {
        private const val OPTIONAL_SCORE_RAW_NAME = "score_dawn_of_triumph"
    }
}
