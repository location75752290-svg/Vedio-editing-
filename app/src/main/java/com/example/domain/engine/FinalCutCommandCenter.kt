package com.example.domain.engine

import android.content.Context
import com.example.domain.db.*
import com.example.domain.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * FinalCutCommandCenter coordinates all Final Cut 8.0 operations:
 * snapshot management, audit execution, variant generation, and quality gate gating.
 */
class FinalCutCommandCenter(
    private val context: Context,
    private val reviewEngine: AIFinalCutReviewEngine = AIFinalCutReviewEngine(),
    private val qualityGateEngine: FinalQualityGateEngine = FinalQualityGateEngine(),
    private val variantEngine: FinalCutVariantEngine = FinalCutVariantEngine()
) {
    private val db = AppDatabase.getDatabase(context)

    /**
     * Executes full Intelligent Final Cut Audit and persists the review in Room.
     */
    suspend fun runFullAudit(
        projectId: String,
        plan: DirectorStoryboardPlan?,
        shots: List<ProductionShot>,
        brief: DirectorBrief?,
        envProfiles: Map<String, EnvironmentContinuityProfile> = emptyMap(),
        characterProfiles: List<CharacterProfile> = emptyList()
    ): FinalCutReview = withContext(Dispatchers.IO) {
        val review = reviewEngine.executeFullReview(
            projectId = projectId,
            plan = plan,
            shots = shots,
            brief = brief,
            envProfiles = envProfiles,
            characterProfiles = characterProfiles,
            analysisMode = FinalCutAnalysisMode.METADATA_REVIEW
        )

        val jsonArray = JSONArray()
        review.issues.forEach { issue ->
            val obj = JSONObject()
            obj.put("id", issue.id)
            obj.put("issueType", issue.issueType)
            obj.put("sceneNumber", issue.sceneNumber)
            obj.put("shotNumber", issue.shotNumber)
            obj.put("currentState", issue.currentState)
            obj.put("suggestedChange", issue.suggestedChange)
            obj.put("reason", issue.reason)
            obj.put("confidence", issue.confidence.toDouble())
            obj.put("status", issue.status.name)
            jsonArray.put(obj)
        }

        val entity = FinalCutReviewEntity(
            id = review.id,
            projectId = review.projectId,
            overallStatus = review.overallStatus.name,
            overallScore = review.overallScore,
            analysisMode = review.analysisMode.name,
            totalIssues = review.totalIssues,
            issuesJson = jsonArray.toString(),
            storyAuditSummary = review.storyAuditSummary,
            visualContinuitySummary = review.visualContinuitySummary,
            pacingSummary = review.pacingSummary,
            audioMasterSummary = review.audioMasterSummary,
            dialogueSyncSummary = review.dialogueSyncSummary,
            platformComplianceSummary = review.platformComplianceSummary,
            timestamp = review.timestamp
        )

        db.finalCutReviewDao().insertReview(entity)
        review
    }

    /**
     * Generates and persists the standard non-destructive edit variants in Room.
     */
    suspend fun generateEditVariants(
        projectId: String,
        shots: List<ProductionShot>,
        brief: DirectorBrief?
    ): List<FinalCutVariantModel> = withContext(Dispatchers.IO) {
        val variants = variantEngine.generateVariants(projectId, shots, brief)
        val entities = variants.map { v ->
            val trimObj = JSONObject()
            v.trimDurations.forEach { (k, dur) -> trimObj.put(k, dur.toDouble()) }

            FinalCutVariantEntity(
                id = v.id,
                projectId = v.projectId,
                variantType = v.variantType.name,
                name = v.name,
                description = v.description,
                estimatedDurationSeconds = v.estimatedDurationSeconds,
                shotOrderJson = JSONArray(v.shotOrderIds).toString(),
                trimOperationsJson = trimObj.toString(),
                transitionOperationsJson = JSONArray(v.transitionsApplied).toString(),
                audioOperationsJson = "{}",
                captionOperationsJson = "{}",
                platformTarget = v.targetPlatform.name,
                createdAt = v.createdAt
            )
        }
        db.finalCutVariantDao().insertVariants(entities)
        variants
    }

    /**
     * Evaluates final Quality Gate barrier before project finalization.
     */
    suspend fun evaluateQualityGate(
        shots: List<ProductionShot>,
        takes: List<ProductionTake>,
        durationSeconds: Float
    ): QualityGateResult = withContext(Dispatchers.Default) {
        qualityGateEngine.evaluateQualityGate(
            shots = shots,
            takes = takes,
            projectDurationSeconds = durationSeconds
        )
    }

    /**
     * Creates and stores a Final Production Report.
     */
    suspend fun createFinalReport(
        projectId: String,
        projectName: String,
        shots: List<ProductionShot>,
        takes: List<ProductionTake>,
        review: FinalCutReview,
        gateResult: QualityGateResult,
        snapshotId: String
    ): FinalProductionReportEntity = withContext(Dispatchers.IO) {
        val approvedCount = takes.count { it.reviewStatus == ReviewStatus.PASS }
        val rejectedCount = takes.count { it.reviewStatus == ReviewStatus.RETAKE_REQUIRED }
        val totalDuration = shots.sumOf { it.durationSeconds.toDouble() }.toFloat()

        val warningsJson = JSONArray(gateResult.warnings).toString()
        val recsJson = JSONArray(review.issues.map { it.suggestedChange }).toString()

        val reportEntity = FinalProductionReportEntity(
            id = UUID.randomUUID().toString(),
            projectId = projectId,
            projectName = projectName,
            totalScenes = shots.maxOfOrNull { it.sceneNumber } ?: 1,
            totalShots = shots.size,
            approvedTakes = approvedCount,
            rejectedTakes = rejectedCount,
            finalDurationSeconds = totalDuration,
            audioStatus = review.audioMasterSummary,
            captionStatus = review.dialogueSyncSummary,
            continuityStatus = review.visualContinuitySummary,
            platformStatus = review.platformComplianceSummary,
            qualityGateStatus = if (gateResult.isReadyForExport) "READY_FOR_EXPORT" else "EXPORT_BLOCKED",
            warningsJson = warningsJson,
            recommendationsJson = recsJson,
            snapshotId = snapshotId,
            timestamp = System.currentTimeMillis()
        )

        db.finalProductionReportDao().insertReport(reportEntity)
        reportEntity
    }
}
