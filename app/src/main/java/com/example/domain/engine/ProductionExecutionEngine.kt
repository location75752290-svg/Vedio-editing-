package com.example.domain.engine

import android.content.Context
import androidx.room.withTransaction
import com.example.domain.db.AppDatabase
import com.example.domain.db.EnvironmentProfileEntity
import com.example.domain.db.ProductionShotEntity
import com.example.domain.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * ProductionExecutionEngine converts a DirectorStoryboardPlan from AI Director 6.0 into
 * a fully structured, recoverable, and executable production workflow in AI Director Studio 7.0.
 */
class ProductionExecutionEngine(private val context: Context? = null) {

    private val db: AppDatabase? = context?.let { AppDatabase.getDatabase(it) }

    /**
     * Converts a DirectorStoryboardPlan from AI Director 6.0 into executable ProductionShots and EnvironmentProfiles.
     */
    fun breakDownPlanToShots(
        projectId: String,
        plan: DirectorStoryboardPlan,
        brief: DirectorBrief
    ): Pair<List<ProductionShot>, List<EnvironmentContinuityProfile>> {
        val shots = mutableListOf<ProductionShot>()
        val envProfiles = mutableListOf<EnvironmentContinuityProfile>()

        plan.sceneList.forEachIndexed { sceneIdx, scene ->
            val sceneNumber = sceneIdx + 1

            // 1. Generate Environment Profile for each scene
            val envProfile = EnvironmentContinuityProfile(
                id = "env_${projectId}_scene_$sceneNumber",
                sceneId = scene.id,
                locationName = scene.environment,
                architecture = "${brief.visualStyle.displayName} architecture, ${scene.environment}",
                weather = "Cinematic Atmospheric Haze",
                timeOfDay = "Late Evening",
                lightingDirection = scene.lighting,
                colorPaletteHex = "#00E5FF, #9D4EDD, #0D0E15",
                backgroundElements = scene.visualDescription,
                atmosphere = scene.musicMood,
                cameraLanguage = "${scene.cameraDirection.displayName}, 35mm Anamorphic"
            )
            envProfiles.add(envProfile)

            // 2. Generate granular Production Shots for this scene
            val baseDuration = scene.durationSeconds
            val shotCount = if (baseDuration > 4.0f) 2 else 1
            val shotDuration = baseDuration / shotCount

            for (shotIdx in 0 until shotCount) {
                val shotNumber = shotIdx + 1
                val isBroll = shotIdx > 0
                val shotType = if (isBroll) CinematicShotType.CLOSE_UP else CinematicShotType.MEDIUM
                val movement = if (isBroll) CameraDirectionType.PAN_RIGHT else scene.cameraDirection

                val shot = ProductionShot(
                    shotId = "shot_${projectId}_s${sceneNumber}_sh$shotNumber",
                    projectId = projectId,
                    sceneId = scene.id,
                    sceneNumber = sceneNumber,
                    shotNumber = shotNumber,
                    shotType = shotType,
                    cameraMovement = movement,
                    lens = "50mm Prime",
                    aperture = if (shotType == CinematicShotType.CLOSE_UP) "f/1.4" else "f/2.8",
                    durationSeconds = shotDuration,
                    visualPrompt = if (isBroll) {
                        "Close-up detail shot: ${scene.visualDescription}, high fidelity cinematic, ${scene.lighting}"
                    } else {
                        if (scene.videoPrompt.isNotBlank()) scene.videoPrompt else scene.visualDescription
                    },
                    negativePrompt = scene.negativePrompt,
                    characterIds = if (scene.characterInfo.isNotBlank()) listOf(scene.characterInfo) else emptyList(),
                    environmentProfileId = envProfile.id,
                    styleProfileId = brief.visualStyle.name,
                    audioCue = scene.sfxSuggestion,
                    beatMarkerMs = (shotIdx * shotDuration * 1000).toLong(),
                    status = ProductionShotStatus.PLANNED,
                    takeCount = 0,
                    approvedTakeId = null
                )
                shots.add(shot)
            }
        }

        return Pair(shots, envProfiles)
    }

    /**
     * Persists the production breakdown into Room database.
     */
    suspend fun persistBreakdown(
        shots: List<ProductionShot>,
        envProfiles: List<EnvironmentContinuityProfile>
    ) = withContext(Dispatchers.IO) {
        db?.let { database ->
            val shotEntities = shots.map { shot ->
                ProductionShotEntity(
                    shotId = shot.shotId,
                    projectId = shot.projectId,
                    sceneId = shot.sceneId,
                    sceneNumber = shot.sceneNumber,
                    shotNumber = shot.shotNumber,
                    shotType = shot.shotType.name,
                    cameraMovement = shot.cameraMovement.name,
                    lens = shot.lens,
                    aperture = shot.aperture,
                    durationSeconds = shot.durationSeconds,
                    visualPrompt = shot.visualPrompt,
                    negativePrompt = shot.negativePrompt,
                    characterIdsJson = shot.characterIds.joinToString(","),
                    environmentProfileId = shot.environmentProfileId,
                    styleProfileId = shot.styleProfileId,
                    audioCue = shot.audioCue,
                    beatMarkerMs = shot.beatMarkerMs,
                    status = shot.status.name,
                    takeCount = shot.takeCount,
                    approvedTakeId = shot.approvedTakeId,
                    createdAt = shot.createdAt,
                    updatedAt = shot.updatedAt
                )
            }
            val envEntities = envProfiles.map { env ->
                EnvironmentProfileEntity(
                    id = env.id,
                    sceneId = env.sceneId,
                    locationName = env.locationName,
                    architecture = env.architecture,
                    weather = env.weather,
                    timeOfDay = env.timeOfDay,
                    lightingDirection = env.lightingDirection,
                    colorPaletteHex = env.colorPaletteHex,
                    backgroundElements = env.backgroundElements,
                    atmosphere = env.atmosphere,
                    cameraLanguage = env.cameraLanguage
                )
            }

            database.withTransaction {
                database.productionShotDao().insertShots(shotEntities)
                envEntities.forEach { entity ->
                    database.environmentProfileDao().insertProfile(entity)
                }
            }
        }
    }

    /**
     * Calculates realistic production progress metrics from shot states.
     */
    fun calculateProgress(
        scenesCount: Int,
        shots: List<ProductionShot>
    ): ProductionProgressModel {
        val totalShots = shots.size
        if (totalShots == 0) {
            return ProductionProgressModel(
                scenesPlanned = scenesCount,
                scenesGenerated = 0,
                shotsPlanned = scenesCount * 2,
                shotsGenerated = 0,
                shotsApproved = 0,
                shotsRequiringRetake = 0,
                failedShots = 0,
                timelineAssembledPercent = 0,
                isAudioComplete = false,
                isQualityAuditPassed = false,
                overallPercentage = 0
            )
        }

        val generatedCount = shots.count {
            it.status in listOf(
                ProductionShotStatus.READY_FOR_REVIEW,
                ProductionShotStatus.APPROVED,
                ProductionShotStatus.RETAKE_REQUIRED,
                ProductionShotStatus.ASSEMBLED
            )
        }
        val approvedCount = shots.count { it.status == ProductionShotStatus.APPROVED || it.status == ProductionShotStatus.ASSEMBLED }
        val retakeCount = shots.count { it.status == ProductionShotStatus.RETAKE_REQUIRED }
        val failedCount = shots.count { it.status == ProductionShotStatus.FAILED }
        val assembledCount = shots.count { it.status == ProductionShotStatus.ASSEMBLED }

        val scenesGenerated = shots.groupBy { it.sceneId }.count { (_, sceneShots) ->
            sceneShots.any { it.status in listOf(ProductionShotStatus.READY_FOR_REVIEW, ProductionShotStatus.APPROVED, ProductionShotStatus.ASSEMBLED) }
        }

        val timelineAssembledPercent = if (totalShots > 0) ((assembledCount.toFloat() / totalShots) * 100).toInt() else 0
        val isAudioComplete = approvedCount > 0 && approvedCount >= totalShots / 2
        val isQualityPassed = retakeCount == 0 && failedCount == 0 && approvedCount > 0

        val weightPlanned = 10
        val weightGenerated = (generatedCount.toFloat() / totalShots) * 40
        val weightApproved = (approvedCount.toFloat() / totalShots) * 30
        val weightAssembled = (timelineAssembledPercent.toFloat() / 100) * 20
        val overall = (weightPlanned + weightGenerated + weightApproved + weightAssembled).toInt().coerceIn(0, 100)

        return ProductionProgressModel(
            scenesPlanned = scenesCount,
            scenesGenerated = scenesGenerated,
            shotsPlanned = totalShots,
            shotsGenerated = generatedCount,
            shotsApproved = approvedCount,
            shotsRequiringRetake = retakeCount,
            failedShots = failedCount,
            timelineAssembledPercent = timelineAssembledPercent,
            isAudioComplete = isAudioComplete,
            isQualityAuditPassed = isQualityPassed,
            overallPercentage = overall
        )
    }

    /**
     * Builds CharacterReferencePackage for a character and provider combination.
     */
    fun buildCharacterReferencePackage(
        character: CharacterProfile,
        isExternalProvider: Boolean = false
    ): CharacterReferencePackage {
        val supportsRef = !isExternalProvider
        return CharacterReferencePackage(
            characterId = character.id,
            characterName = character.name,
            referenceImageUri = character.referenceImageUri,
            appearanceLock = "${character.appearance}, ${character.skinTone} skin, ${character.ageRange}",
            wardrobeLock = character.clothing,
            hairLock = character.hair,
            distinctiveFeatures = character.personality,
            voiceProfile = character.voiceProfileId,
            isReferenceSupported = supportsRef,
            supportMessage = if (supportsRef) "REFERENCE LOCK: ACTIVE (VisionCut 2.5D Engine)" else "REFERENCE SUPPORT: NOT AVAILABLE (External Provider)"
        )
    }
}
