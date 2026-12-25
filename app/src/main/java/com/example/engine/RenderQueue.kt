package com.example.engine

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue

data class RenderJob(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val durationSeconds: Float = 10f,
    val onComplete: (String) -> Unit = {},
    val onError: (String) -> Unit = {}
)

data class RenderQueueStatus(
    val activeJob: RenderJob? = null,
    val activeJobIndex: Int = 0,
    val totalJobs: Int = 0,
    val progressPercent: Int = 0,
    val notificationText: String = "",
    val isRendering: Boolean = false,
    val completedJobs: List<RenderJob> = emptyList(),
    val rejectedJobs: List<RenderJob> = emptyList()
)

object RenderQueue {
    private val queue = ConcurrentLinkedQueue<RenderJob>()

    private val _status = MutableStateFlow(RenderQueueStatus())
    val status: StateFlow<RenderQueueStatus> = _status.asStateFlow()

    /**
     * Records a requested job honestly without fabricating render progress or fake MP4 URIs.
     * Real video rendering uses Media3 Transformer via VideoEditorScreen / ExportMaster.
     */
    fun add(job: RenderJob) {
        val reason = "Background queue rendering is unavailable for '${job.title}'. Open a real video in the Video Editor to export with Media3."
        queue.add(job)
        val updatedRejected = _status.value.rejectedJobs + job
        _status.value = _status.value.copy(
            activeJob = null,
            totalJobs = _status.value.totalJobs + 1,
            progressPercent = 0,
            isRendering = false,
            notificationText = reason,
            rejectedJobs = updatedRejected
        )
        queue.remove(job)
        job.onError(reason)
    }

    fun clearQueue() {
        queue.clear()
        _status.value = RenderQueueStatus()
    }
}
