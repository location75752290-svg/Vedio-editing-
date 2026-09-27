package com.example.engine

import com.example.domain.model.ScriptAnalysisData
import com.example.domain.model.TextToVideoScene
import java.util.UUID

/**
 * Authoritative 13-Stage Generation Pipeline:
 * 1. SCRIPT_ANALYSIS
 * 2. STORYBOARD_GENERATION
 * 3. SCENE_PLANNING
 * 4. VISUAL_PROMPT_GENERATION
 * 5. VISUAL_GENERATION
 * 6. VOICE_GENERATION
 * 7. CAPTION_GENERATION
 * 8. MUSIC_GENERATION
 * 9. SFX_GENERATION
 * 10. SCENE_ASSEMBLY
 * 11. TIMELINE_ASSEMBLY
 * 12. AI_POLISH
 * 13. EXPORT_PREPARATION
 */
enum class GenerationStage(val stepIndex: Int, val displayName: String, val shortLabel: String) {
    IDLE(0, "Ready to Generate", "Ready"),

    SCRIPT_ANALYSIS(1, "AI Script Analysis", "Script Analysis"),
    STORYBOARD_GENERATION(2, "Storyboard Generation", "Storyboard"),
    SCENE_PLANNING(3, "Scene Planning & Structure", "Scene Planning"),
    VISUAL_PROMPT_GENERATION(4, "Visual Prompt Generation", "Visual Prompts"),
    VISUAL_GENERATION(5, "Visual Generation", "Visual Generation"),
    VOICE_GENERATION(6, "Voiceover Synthesis", "Voiceover"),
    CAPTION_GENERATION(7, "Kinetic Caption Generation", "Captions"),
    MUSIC_GENERATION(8, "AI Dynamic Score Bed", "Music"),
    SFX_GENERATION(9, "Cinematic Sound Effects", "SFX"),
    SCENE_ASSEMBLY(10, "Scene Video Assembly", "Scene Assembly"),
    TIMELINE_ASSEMBLY(11, "Multi-Track Timeline Assembly", "Timeline Assembly"),
    AI_POLISH(12, "AI Quality Polish", "AI Polish"),
    EXPORT_PREPARATION(13, "Export & Delivery Preparation", "Export Ready"),

    // Terminal Lifecycle States
    COMPLETED(14, "Generation Complete", "Complete"),
    FAILED(-1, "Generation Error", "Failed"),
    CANCELLED(-2, "Generation Cancelled", "Cancelled");

    val isCanonicalStage: Boolean
        get() = stepIndex in 1..13

    companion object {
        val canonical13Stages: List<GenerationStage> by lazy {
            listOf(
                SCRIPT_ANALYSIS,
                STORYBOARD_GENERATION,
                SCENE_PLANNING,
                VISUAL_PROMPT_GENERATION,
                VISUAL_GENERATION,
                VOICE_GENERATION,
                CAPTION_GENERATION,
                MUSIC_GENERATION,
                SFX_GENERATION,
                SCENE_ASSEMBLY,
                TIMELINE_ASSEMBLY,
                AI_POLISH,
                EXPORT_PREPARATION
            )
        }
    }
}

enum class SceneMediaMode(val label: String, val isNativeVideo: Boolean) {
    NATIVE_AI_VIDEO("Native AI Video", true),
    AI_IMAGE_MOTION("AI Image + Motion Video", false),
    DEMO_SAMPLE("Demo Sample Video", false),
    PENDING("Queued", false),
    FAILED("Failed", false)
}

data class StageChecklistItem(
    val stage: GenerationStage,
    val label: String,
    val isCompleted: Boolean,
    val isActive: Boolean
)

data class TextToVideoGenerationSession(
    val sessionId: String = UUID.randomUUID().toString(),
    val projectId: String,
    val prompt: String,
    val script: ScriptAnalysisData? = null,
    val scenes: List<TextToVideoScene> = emptyList(),
    val currentStage: GenerationStage = GenerationStage.IDLE,
    val stageMessage: String = "Ready",
    val completedScenes: Int = 0,
    val totalScenes: Int = 0,
    val failedScenes: Int = 0,
    val failedSceneIndices: List<Int> = emptyList(),
    val progress: Float = 0.0f,
    val providerStatuses: Map<String, ProviderStatus> = emptyMap(),
    val isCancelled: Boolean = false,
    val isPaused: Boolean = false,
    val error: String? = null,
    val activeJobId: String? = null,
    val startTimeMs: Long = System.currentTimeMillis(),
    val updatedTimeMs: Long = System.currentTimeMillis()
) {
    val isRunning: Boolean
        get() = !isCancelled && !isPaused &&
                currentStage != GenerationStage.IDLE &&
                currentStage != GenerationStage.COMPLETED &&
                currentStage != GenerationStage.FAILED &&
                currentStage != GenerationStage.CANCELLED

    val isTerminal: Boolean
        get() = currentStage == GenerationStage.COMPLETED ||
                currentStage == GenerationStage.FAILED ||
                currentStage == GenerationStage.CANCELLED

    val canResume: Boolean
        get() = (isPaused || currentStage == GenerationStage.FAILED) && !isCancelled

    fun getStageChecklist(): List<StageChecklistItem> {
        return GenerationStage.canonical13Stages.map { stage ->
            val isCompleted = when {
                currentStage == GenerationStage.COMPLETED -> true
                currentStage.stepIndex > stage.stepIndex -> true
                else -> false
            }
            val isActive = currentStage == stage
            StageChecklistItem(stage, "${stage.stepIndex}. ${stage.shortLabel}", isCompleted, isActive)
        }
    }
}
