package com.example.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Environment
import com.example.domain.model.ExportRecord
import com.example.domain.model.SharePlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File

@Deprecated(
    message = "Simulated exporter stub removed. Use Media3 Transformer via VideoEditorExportCoordinator or ExportMaster for real MP4 rendering and Gallery saving."
)
class MediaCodecVideoExporter(private val context: Context) {

    /**
     * Builds an illustrative FFmpeg CLI string. No FFmpeg binary is bundled in this app.
     */
    @Deprecated("No FFmpeg runtime is bundled in StoryForge; use Media3 Transformer instead.")
    fun buildFFmpegCommand(
        inputVideoUri: String,
        outputFilePath: String,
        resolutionWidth: Int,
        resolutionHeight: Int,
        framerate: Int,
        bitrateKbps: Int = 12000
    ): String {
        return "-i \"$inputVideoUri\" -vf scale=${resolutionWidth}:${resolutionHeight} -r $framerate -b:v ${bitrateKbps}k -c:v libx264 -preset fast -c:a aac -b:a 192k \"$outputFilePath\""
    }

    /**
     * Deprecated stub: immediately reports that legacy simulated MediaCodec encoding is disabled.
     * Never simulates frame encoding progress or fabricates output file sizes.
     */
    @Deprecated("Use Media3 Transformer via VideoEditorExportCoordinator or ExportMaster.")
    fun renderAndExportVideo(
        projectTitle: String,
        platform: SharePlatform,
        resolutionStr: String,
        framerateStr: String,
        durationSeconds: Float
    ): Flow<ExportRenderProgress> = flow {
        val errorMsg = "Legacy MediaCodec exporter is disabled because no multitrack MediaCodec encoder is attached. Open a real video in the Video Editor to render with Media3 Transformer."
        emit(
            ExportRenderProgress(
                progress = 0f,
                statusText = errorMsg,
                completedRecord = null,
                isError = true,
                errorMessage = errorMsg
            )
        )
    }.flowOn(Dispatchers.IO)
}

data class ExportRenderProgress(
    val progress: Float,
    val statusText: String,
    val completedRecord: ExportRecord? = null,
    val isError: Boolean = false,
    val errorMessage: String? = null
)
