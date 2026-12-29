package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.util.Log
import com.example.domain.model.ProjectBgRemoverConfig
import com.example.domain.model.ProjectCropConfig
import com.example.domain.model.ProjectFilterConfig
import com.example.domain.model.VisionCutProjectData
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class VcpErrorReason {
    NOT_FOUND,
    UNSAFE_PATH,
    TOO_LARGE,
    EMPTY_FILE,
    CORRUPT_JSON,
    INCOMPLETE_DATA,
    INCOMPATIBLE_VERSION,
    IO_ERROR
}

sealed class VcpLoadResult {
    data class Success(val project: VisionCutProjectData) : VcpLoadResult()
    data class Error(val reason: VcpErrorReason, val message: String) : VcpLoadResult()
}

object ProjectFileManager {

    private const val TAG = "ProjectFileManager"
    private const val PROJECTS_DIR_NAME = "Documents/VisionCutAI/Projects"
    private const val THUMBNAILS_DIR_NAME = "Documents/VisionCutAI/Thumbnails"
    private const val VCP_EXTENSION = ".vcp"
    private const val CURRENT_SCHEMA_VERSION = "1.8"
    private const val MAX_PROJECT_NAME_LENGTH = 64
    private const val MAX_ID_LENGTH = 48
    const val MAX_VCP_FILE_SIZE_BYTES = 10L * 1024L * 1024L // 10 MB

    private val SUPPORTED_VERSION_REGEX = Regex("^1(\\.\\d+)*$")
    private val UNSAFE_NAME_REGEX = Regex("[^a-zA-Z0-9_\\-]")
    private val saveMutex = Mutex()

    private val gson: Gson by lazy {
        GsonBuilder()
            .setPrettyPrinting()
            .serializeNulls()
            .create()
    }

    /**
     * Gets the target directory for saving .vcp project files.
     */
    fun getProjectsDir(context: Context): File {
        val publicDocDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
            "VisionCutAI/Projects"
        )
        if (!publicDocDir.exists()) {
            publicDocDir.mkdirs()
        }

        if (publicDocDir.exists() && publicDocDir.canWrite()) {
            return publicDocDir
        }

        // Fallback to app external storage if public directory is unavailable
        val appSpecificDir = File(context.getExternalFilesDir(null), PROJECTS_DIR_NAME)
        if (!appSpecificDir.exists()) {
            appSpecificDir.mkdirs()
        }
        return appSpecificDir
    }

    /**
     * All allowed directories where .vcp project files may live.
     * Matches FileProvider roots in res/xml/file_paths.xml.
     */
    internal fun getAllowedProjectsDirs(context: Context): List<File> {
        val dirs = mutableListOf<File>()
        try {
            dirs.add(
                File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                    "VisionCutAI/Projects"
                )
            )
        } catch (e: Exception) {
            Log.w(TAG, "Public documents directory unavailable: ${e.message}")
        }
        context.getExternalFilesDir(null)?.let { externalFiles ->
            dirs.add(File(externalFiles, PROJECTS_DIR_NAME))
        }
        return dirs.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
    }

    /**
     * Gets directory for storing project thumbnails.
     */
    fun getThumbnailsDir(context: Context): File {
        val thumbDir = File(context.getExternalFilesDir(null), THUMBNAILS_DIR_NAME)
        if (!thumbDir.exists()) {
            thumbDir.mkdirs()
        }
        return thumbDir
    }

    internal fun isWithinDirectory(candidate: File, baseDir: File): Boolean {
        return try {
            val baseCanonical = baseDir.canonicalPath
            val candidateCanonical = candidate.canonicalPath
            val basePrefix = if (baseCanonical.endsWith(File.separator)) baseCanonical else baseCanonical + File.separator
            candidateCanonical.startsWith(basePrefix)
        } catch (e: Exception) {
            Log.w(TAG, "Canonical path check failed: ${e.message}")
            false
        }
    }

    internal fun isAllowedProjectFilePath(context: Context, file: File): Boolean {
        if (!file.name.endsWith(VCP_EXTENSION, ignoreCase = true)) return false
        return getAllowedProjectsDirs(context).any { dir -> isWithinDirectory(file, dir) }
    }

    internal fun isAllowedThumbnailFilePath(context: Context, file: File): Boolean {
        return isWithinDirectory(file, getThumbnailsDir(context))
    }

    private fun sanitizeFileToken(raw: String, fallback: String, maxLen: Int): String {
        val cleaned = raw.replace(UNSAFE_NAME_REGEX, "_").trim('_')
        return cleaned.ifBlank { fallback }.take(maxLen)
    }

    private fun resolveTargetProjectFile(context: Context, project: VisionCutProjectData): File {
        if (project.filePath.isNotBlank()) {
            val existing = File(project.filePath)
            if (isAllowedProjectFilePath(context, existing)) {
                val canonical = runCatching { existing.canonicalFile }.getOrDefault(existing)
                canonical.parentFile?.let { if (!it.exists()) it.mkdirs() }
                return canonical
            } else {
                Log.w(TAG, "Rejected unsafe existing project filePath; saving inside allowed projects directory.")
            }
        }

        val projectsDir = getProjectsDir(context)
        val sanitizedName = sanitizeFileToken(project.name, "VisionCut_Project", MAX_PROJECT_NAME_LENGTH)
        val safeId = sanitizeFileToken(project.id, UUID.randomUUID().toString().take(8), MAX_ID_LENGTH)
        val fileName = "${sanitizedName}_${safeId}$VCP_EXTENSION"
        return File(projectsDir, fileName)
    }

    /**
     * Atomically writes bytes to targetFile using a sibling temp file, flush, fsync, and safe rename.
     */
    private fun writeFileAtomically(targetFile: File, writeBlock: (FileOutputStream) -> Unit) {
        val parentDir = targetFile.parentFile
            ?: throw IllegalStateException("Target file has no parent directory: ${targetFile.name}")
        if (!parentDir.exists() && !parentDir.mkdirs()) {
            throw IllegalStateException("Failed to create directory: ${parentDir.name}")
        }

        val tempFile = File(parentDir, ".${targetFile.name}.${UUID.randomUUID()}.tmp")
        val backupFile = File(parentDir, ".${targetFile.name}.${UUID.randomUUID()}.bak")
        var movedOriginalToBackup = false

        try {
            FileOutputStream(tempFile).use { fos ->
                writeBlock(fos)
                fos.flush()
                fos.fd.sync()
            }

            if (!tempFile.exists() || tempFile.length() == 0L) {
                throw IllegalStateException("Temporary file write produced empty output")
            }

            // First try direct atomic rename (POSIX replaces existing target on same mount)
            if (tempFile.renameTo(targetFile)) {
                return
            }

            // Safe backup-and-replace fallback if direct rename fails
            if (targetFile.exists()) {
                if (!targetFile.renameTo(backupFile)) {
                    throw IllegalStateException("Unable to prepare backup before replacing ${targetFile.name}")
                }
                movedOriginalToBackup = true
            }

            if (!tempFile.renameTo(targetFile)) {
                if (movedOriginalToBackup && backupFile.exists()) {
                    backupFile.renameTo(targetFile)
                }
                throw IllegalStateException("Atomic rename failed for ${targetFile.name}")
            }

            if (movedOriginalToBackup && backupFile.exists()) {
                backupFile.delete()
            }
        } finally {
            if (tempFile.exists()) {
                tempFile.delete()
            }
            if (backupFile.exists() && targetFile.exists() && targetFile.length() > 0L) {
                backupFile.delete()
            }
        }
    }

    /**
     * Saves a VisionCutProjectData object atomically as a JSON file (.vcp).
     * Updates existing project file in place instead of creating duplicate timestamped files.
     */
    suspend fun saveProject(
        context: Context,
        project: VisionCutProjectData
    ): File = withContext(Dispatchers.IO) {
        saveMutex.withLock {
            val timestamp = System.currentTimeMillis()
            val normalizedId = project.id.ifBlank { "vcp_${UUID.randomUUID().toString().take(12)}" }
            val normalizedName = project.name.ifBlank { "VisionCut_Project" }
            val projectFile = resolveTargetProjectFile(
                context,
                project.copy(id = normalizedId, name = normalizedName)
            )

            // Keep existing thumbnail only if it sits inside the app thumbnails dir; otherwise regenerate if possible
            val validExistingThumb = project.thumbnailPath.takeIf { path ->
                path.isNotBlank() && isAllowedThumbnailFilePath(context, File(path)) && File(path).isFile
            } ?: ""

            val thumbnailPath = if (validExistingThumb.isBlank() && project.videoUri.isNotBlank()) {
                val safeThumbKey = sanitizeFileToken(normalizedId, UUID.randomUUID().toString().take(8), MAX_ID_LENGTH)
                generateAndSaveThumbnail(context, safeThumbKey, project.videoUri) ?: ""
            } else {
                validExistingThumb
            }

            val updatedProject = project.copy(
                version = CURRENT_SCHEMA_VERSION,
                id = normalizedId,
                name = normalizedName,
                lastModifiedMs = timestamp,
                filePath = projectFile.absolutePath,
                thumbnailPath = thumbnailPath
            )

            val jsonBytes = gson.toJson(updatedProject).toByteArray(Charsets.UTF_8)
            if (jsonBytes.size > MAX_VCP_FILE_SIZE_BYTES) {
                throw IllegalStateException("Project file exceeds maximum allowed size (${MAX_VCP_FILE_SIZE_BYTES} bytes)")
            }

            writeFileAtomically(projectFile) { fos ->
                fos.write(jsonBytes)
            }

            projectFile
        }
    }

    /**
     * Shares / Exports a .vcp project file using FileProvider after canonical path validation.
     * Returns true if the share chooser was launched, false if validation or sharing failed.
     */
    fun shareProjectFile(context: Context, project: VisionCutProjectData): Boolean {
        val candidateFile = when {
            project.filePath.isNotBlank() -> File(project.filePath)
            project.id.isNotBlank() -> {
                val sanitizedName = sanitizeFileToken(project.name, "VisionCut_Project", MAX_PROJECT_NAME_LENGTH)
                val safeId = sanitizeFileToken(project.id, "", MAX_ID_LENGTH)
                if (safeId.isBlank()) return false
                getAllowedProjectsDirs(context)
                    .map { dir -> File(dir, "${sanitizedName}_${safeId}$VCP_EXTENSION") }
                    .firstOrNull { it.exists() && it.isFile }
                    ?: return false
            }
            else -> return false
        }

        if (!isAllowedProjectFilePath(context, candidateFile)) {
            Log.w(TAG, "Refused to share project file outside allowed directories")
            return false
        }

        val canonicalFile = runCatching { candidateFile.canonicalFile }.getOrNull() ?: return false
        if (!canonicalFile.exists() || !canonicalFile.isFile || canonicalFile.length() == 0L) {
            return false
        }

        return try {
            val contentUri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                canonicalFile
            )
            val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(android.content.Intent.EXTRA_STREAM, contentUri)
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooserIntent = android.content.Intent.createChooser(shareIntent, "Share .vcp Project")
            if (context !is android.app.Activity) {
                chooserIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooserIntent)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Failed to share .vcp project file: ${e.message}")
            false
        }
    }

    /**
     * Reads UTF-8 text from an InputStream with a strict upper byte limit to prevent OOM.
     * Returns null if stream exceeds maxBytes.
     */
    private fun readUtf8Bounded(inputStream: InputStream, maxBytes: Long): String? {
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        var total = 0L
        while (true) {
            val read = inputStream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun JsonElement?.isValidStringPrimitive(allowEmpty: Boolean = true): Boolean {
        if (this == null || !isJsonPrimitive || !asJsonPrimitive.isString) return false
        return allowEmpty || asString.isNotBlank()
    }

    private fun JsonElement?.isValidNonNegativeNumber(): Boolean {
        if (this == null || !isJsonPrimitive || !asJsonPrimitive.isNumber) return false
        return runCatching { asDouble >= 0.0 && asDouble.isFinite() }.getOrDefault(false)
    }

    /**
     * Validates raw JSON text and safely deserializes into a sanitized VisionCutProjectData.
     */
    internal fun parseAndValidateVcpJson(rawJson: String): VcpLoadResult {
        if (rawJson.isBlank()) {
            return VcpLoadResult.Error(VcpErrorReason.EMPTY_FILE, "Project file is empty.")
        }

        val rootElement = try {
            JsonParser.parseString(rawJson)
        } catch (e: JsonParseException) {
            return VcpLoadResult.Error(VcpErrorReason.CORRUPT_JSON, "Project file contains invalid JSON.")
        } catch (e: IllegalStateException) {
            return VcpLoadResult.Error(VcpErrorReason.CORRUPT_JSON, "Project file could not be parsed.")
        }

        if (!rootElement.isJsonObject) {
            return VcpLoadResult.Error(VcpErrorReason.CORRUPT_JSON, "Project file root must be a JSON object.")
        }

        val obj: JsonObject = rootElement.asJsonObject

        // Validate schema version if present
        val versionElement = obj.get("version")
        if (versionElement != null && !versionElement.isJsonNull) {
            if (!versionElement.isValidStringPrimitive(allowEmpty = false)) {
                return VcpLoadResult.Error(VcpErrorReason.INCOMPATIBLE_VERSION, "Project version field is invalid.")
            }
            val version = versionElement.asString.trim()
            if (!SUPPORTED_VERSION_REGEX.matches(version)) {
                return VcpLoadResult.Error(
                    VcpErrorReason.INCOMPATIBLE_VERSION,
                    "Unsupported .vcp schema version: $version"
                )
            }
        }

        // Validate required core fields
        if (!obj.get("id").isValidStringPrimitive(allowEmpty = false)) {
            return VcpLoadResult.Error(VcpErrorReason.INCOMPLETE_DATA, "Project is missing a valid id.")
        }
        if (!obj.get("name").isValidStringPrimitive(allowEmpty = false)) {
            return VcpLoadResult.Error(VcpErrorReason.INCOMPLETE_DATA, "Project is missing a valid name.")
        }

        // Validate optional string fields when present (reject non-string JSON types)
        val optionalStringFields = listOf("videoUri", "videoName", "musicUri", "thumbnailPath", "filePath")
        for (field in optionalStringFields) {
            val el = obj.get(field)
            if (el != null && !el.isJsonNull && !el.isValidStringPrimitive(allowEmpty = true)) {
                return VcpLoadResult.Error(VcpErrorReason.CORRUPT_JSON, "Field '$field' must be a string.")
            }
        }

        // Validate optional numeric fields when present
        val optionalNonNegNumericFields = listOf("createdTimeMs", "lastModifiedMs", "videoDurationMs", "projectDuration", "playheadPositionMs")
        for (field in optionalNonNegNumericFields) {
            val el = obj.get(field)
            if (el != null && !el.isJsonNull && !el.isValidNonNegativeNumber()) {
                return VcpLoadResult.Error(VcpErrorReason.INCOMPLETE_DATA, "Field '$field' must be a non-negative number.")
            }
        }

        val speedEl = obj.get("speed")
        if (speedEl != null && !speedEl.isJsonNull && (!speedEl.isValidNonNegativeNumber() || runCatching { speedEl.asFloat <= 0f }.getOrDefault(true))) {
            return VcpLoadResult.Error(VcpErrorReason.INCOMPLETE_DATA, "Field 'speed' must be a positive number.")
        }

        // Validate container types to guard against corrupt/mismatched structures
        val arrayFields = listOf("cuts", "text", "keyframes", "captions", "music")
        for (field in arrayFields) {
            val el = obj.get(field)
            if (el != null && !el.isJsonNull && !el.isJsonArray) {
                return VcpLoadResult.Error(VcpErrorReason.CORRUPT_JSON, "Field '$field' must be an array.")
            }
        }

        val objectFields = listOf("crop", "filters", "bgRemover")
        for (field in objectFields) {
            val el = obj.get(field)
            if (el != null && !el.isJsonNull && !el.isJsonObject) {
                return VcpLoadResult.Error(VcpErrorReason.CORRUPT_JSON, "Field '$field' must be an object.")
            }
        }

        return try {
            val parsed = gson.fromJson(obj, VisionCutProjectData::class.java)
                ?: return VcpLoadResult.Error(VcpErrorReason.CORRUPT_JSON, "Project deserialization returned null.")
            VcpLoadResult.Success(sanitizeDeserializedProject(parsed))
        } catch (e: Exception) {
            Log.w(TAG, "Gson deserialization failed: ${e.message}")
            VcpLoadResult.Error(VcpErrorReason.CORRUPT_JSON, "Project file structure is corrupted.")
        }
    }

    /**
     * Guards Kotlin non-null fields against nulls injected by Gson on partial/null-containing JSON.
     */
    @Suppress("UNNECESSARY_ELVIS", "USELESS_ELVIS")
    private fun sanitizeDeserializedProject(raw: VisionCutProjectData): VisionCutProjectData {
        val safeCrop = (raw.crop ?: ProjectCropConfig()).let { c ->
            c.copy(
                ratio = c.ratio ?: "Original",
                rotationDegrees = if (c.rotationDegrees.isFinite()) c.rotationDegrees else 0f
            )
        }
        val safeFilters = (raw.filters ?: ProjectFilterConfig()).let { f ->
            f.copy(
                filterName = f.filterName ?: "None",
                intensity = if (f.intensity.isFinite()) f.intensity.coerceIn(0f, 1f) else 1.0f,
                perFilterIntensities = f.perFilterIntensities ?: emptyMap()
            )
        }
        val safeBgRemover = (raw.bgRemover ?: ProjectBgRemoverConfig()).let { b ->
            b.copy(
                mode = b.mode ?: "green_screen",
                colorHex = b.colorHex ?: "#00FF00",
                replaceBgUri = b.replaceBgUri ?: ""
            )
        }
        val safeCuts = (raw.cuts ?: emptyList()).filterNotNull().map { cut ->
            cut.copy(
                label = cut.label ?: "",
                filterName = cut.filterName ?: "Normal",
                filterIntensity = if (cut.filterIntensity.isFinite()) cut.filterIntensity.coerceIn(0f, 1f) else 1.0f,
                speed = if (cut.speed.isFinite() && cut.speed > 0f) cut.speed else 1.0f,
                perFilterIntensities = cut.perFilterIntensities ?: emptyMap(),
                transitionToNext = cut.transitionToNext?.let { tr ->
                    tr.copy(
                        type = (tr.type ?: com.example.domain.model.ClipTransitionConfig.TYPE_CROSS_DISSOLVE)
                            .ifBlank { com.example.domain.model.ClipTransitionConfig.TYPE_NONE },
                        durationMs = tr.durationMs.coerceIn(0L, 4000L),
                        direction = tr.direction ?: "Left"
                    )
                },
                incomingTransition = cut.incomingTransition?.let { tr ->
                    tr.copy(
                        type = (tr.type ?: com.example.domain.model.ClipTransitionConfig.TYPE_FADE_IN)
                            .ifBlank { com.example.domain.model.ClipTransitionConfig.TYPE_NONE },
                        durationMs = tr.durationMs.coerceIn(0L, 4000L),
                        direction = tr.direction ?: "Left"
                    )
                },
                clipEffects = cut.clipEffects?.let { fx ->
                    fx.copy(
                        capCutFx = fx.capCutFx ?: "None",
                        clipAnimation = fx.clipAnimation ?: "None",
                        blurAmount = if (fx.blurAmount.isFinite()) fx.blurAmount.coerceIn(0f, 100f) else 0f
                    )
                }
            )
        }
        val safeText = (raw.text ?: emptyList()).filterNotNull().map { t ->
            t.copy(
                text = t.text ?: "",
                colorHex = (t.colorHex ?: "#FFFFFF").ifBlank { "#FFFFFF" },
                fontSizeSp = if (t.fontSizeSp.isFinite() && t.fontSizeSp > 0f) t.fontSizeSp.coerceIn(8f, 120f) else 24f,
                fontName = t.fontName ?: "Medium",
                fontStyle = t.fontStyle ?: "Sans",
                backgroundColorHex = (t.backgroundColorHex ?: "#00000000").ifBlank { "#00000000" },
                strokeColorHex = (t.strokeColorHex ?: "#000000").ifBlank { "#000000" },
                strokeWidth = if (t.strokeWidth.isFinite()) t.strokeWidth.coerceIn(0f, 24f) else 0f,
                opacity = if (t.opacity.isFinite()) t.opacity.coerceIn(0f, 1f) else 1f,
                rotationDegrees = if (t.rotationDegrees.isFinite()) t.rotationDegrees else 0f,
                scale = if (t.scale.isFinite() && t.scale > 0f) t.scale.coerceIn(0.1f, 5f) else 1f,
                alignment = (t.alignment ?: "Center").ifBlank { "Center" },
                entryAnimation = (t.entryAnimation ?: "None").ifBlank { "None" },
                exitAnimation = (t.exitAnimation ?: "None").ifBlank { "None" },
                textAnimation = (t.textAnimation ?: "None").ifBlank { "None" }
            )
        }
        val safeMultitrack = raw.multitrackState?.let { mt ->
            val safeOverlays = (mt.overlayClips ?: emptyList()).filterNotNull().map { ov ->
                ov.copy(
                    label = ov.label ?: "Overlay",
                    uri = ov.uri ?: "",
                    durationMs = ov.durationMs.coerceAtLeast(TimelineOverlayClip.MIN_CLIP_DURATION_MS),
                    opacity = if (ov.opacity.isFinite()) ov.opacity.coerceIn(0f, 1f) else 1f,
                    scale = if (ov.scale.isFinite()) ov.scale.coerceIn(0.08f, 2f) else 0.35f,
                    anchorX = if (ov.anchorX.isFinite()) ov.anchorX.coerceIn(0f, 1f) else 0.78f,
                    anchorY = if (ov.anchorY.isFinite()) ov.anchorY.coerceIn(0f, 1f) else 0.78f,
                    cropMode = (ov.cropMode ?: "Fit").ifBlank { "Fit" },
                    cornerPreset = (ov.cornerPreset ?: "Bottom-Right").ifBlank { "Bottom-Right" },
                    volumePercent = if (ov.volumePercent.isFinite()) ov.volumePercent.coerceIn(0f, 200f) else 100f
                )
            }
            val safeMtTexts = (mt.textClips ?: emptyList()).filterNotNull().map { t ->
                t.copy(
                    text = t.text ?: "",
                    colorHex = (t.colorHex ?: "#FFFFFF").ifBlank { "#FFFFFF" },
                    fontSizeSp = if (t.fontSizeSp.isFinite() && t.fontSizeSp > 0f) t.fontSizeSp.coerceIn(8f, 120f) else 24f,
                    fontName = t.fontName ?: "Medium",
                    fontStyle = t.fontStyle ?: "Sans",
                    backgroundColorHex = (t.backgroundColorHex ?: "#00000000").ifBlank { "#00000000" },
                    strokeColorHex = (t.strokeColorHex ?: "#000000").ifBlank { "#000000" },
                    strokeWidth = if (t.strokeWidth.isFinite()) t.strokeWidth.coerceIn(0f, 24f) else 0f,
                    opacity = if (t.opacity.isFinite()) t.opacity.coerceIn(0f, 1f) else 1f,
                    rotationDegrees = if (t.rotationDegrees.isFinite()) t.rotationDegrees else 0f,
                    scale = if (t.scale.isFinite() && t.scale > 0f) t.scale.coerceIn(0.1f, 5f) else 1f,
                    alignment = (t.alignment ?: "Center").ifBlank { "Center" },
                    entryAnimation = (t.entryAnimation ?: "None").ifBlank { "None" },
                    exitAnimation = (t.exitAnimation ?: "None").ifBlank { "None" },
                    textAnimation = (t.textAnimation ?: "None").ifBlank { "None" }
                )
            }
            mt.copy(
                trackSettings = mt.trackSettings ?: MultitrackTimelineState.defaultTrackSettings(),
                overlayClips = safeOverlays,
                textClips = safeMtTexts,
                selectedTrackId = mt.selectedTrackId ?: TimelineTrackIds.V1_MAIN,
                selectedItemId = mt.selectedItemId ?: ""
            )
        }
        val safeSpeed = if (raw.speed.isFinite() && raw.speed > 0f) raw.speed else 1.0f

        return raw.copy(
            version = (raw.version ?: "1.0").ifBlank { "1.0" },
            id = raw.id ?: "",
            name = raw.name ?: "VisionCut_Project",
            createdTimeMs = raw.createdTimeMs.coerceAtLeast(0L),
            lastModifiedMs = raw.lastModifiedMs.coerceAtLeast(0L),
            videoUri = raw.videoUri ?: "",
            videoName = raw.videoName ?: "",
            videoDurationMs = raw.videoDurationMs.coerceAtLeast(0L),
            projectDuration = if (raw.projectDuration.isFinite()) raw.projectDuration.coerceAtLeast(0f) else 0f,
            playheadPositionMs = raw.playheadPositionMs.coerceAtLeast(0L),
            musicUri = raw.musicUri ?: "",
            cuts = safeCuts,
            crop = safeCrop,
            speed = safeSpeed,
            filters = safeFilters,
            text = safeText,
            keyframes = (raw.keyframes ?: emptyList()).filterNotNull(),
            captions = (raw.captions ?: emptyList()).filterNotNull(),
            music = (raw.music ?: emptyList()).filterNotNull(),
            bgRemover = safeBgRemover,
            thumbnailPath = raw.thumbnailPath ?: "",
            filePath = raw.filePath ?: "",
            pipOverlayUri = raw.pipOverlayUri ?: "",
            freezeFrameUri = raw.freezeFrameUri ?: "",
            freezeFrameDurationSec = if (raw.freezeFrameDurationSec.isFinite()) raw.freezeFrameDurationSec.coerceAtLeast(0f) else 0f,
            multitrackState = safeMultitrack
        )
    }

    /**
     * Loads and validates a .vcp project file, returning a typed result with failure details.
     */
    suspend fun loadProjectResultFromFile(file: File): VcpLoadResult = withContext(Dispatchers.IO) {
        try {
            if (!file.exists() || !file.isFile) {
                return@withContext VcpLoadResult.Error(VcpErrorReason.NOT_FOUND, "Project file not found.")
            }
            val length = file.length()
            if (length <= 0L) {
                return@withContext VcpLoadResult.Error(VcpErrorReason.EMPTY_FILE, "Project file is empty.")
            }
            if (length > MAX_VCP_FILE_SIZE_BYTES) {
                return@withContext VcpLoadResult.Error(VcpErrorReason.TOO_LARGE, "Project file exceeds 10 MB limit.")
            }
            val rawJson = file.inputStream().use { readUtf8Bounded(it, MAX_VCP_FILE_SIZE_BYTES) }
                ?: return@withContext VcpLoadResult.Error(VcpErrorReason.TOO_LARGE, "Project file exceeds 10 MB limit.")
            parseAndValidateVcpJson(rawJson)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read .vcp file '${file.name}': ${e.message}")
            VcpLoadResult.Error(VcpErrorReason.IO_ERROR, "Unable to read project file.")
        }
    }

    /**
     * Loads a project from a .vcp file path. Returns null if invalid, oversized, or corrupted.
     */
    suspend fun loadProjectFromFile(file: File): VisionCutProjectData? = withContext(Dispatchers.IO) {
        when (val result = loadProjectResultFromFile(file)) {
            is VcpLoadResult.Success -> result.project
            is VcpLoadResult.Error -> {
                Log.w(TAG, "Skipped .vcp file '${file.name}': ${result.reason} (${result.message})")
                null
            }
        }
    }

    /**
     * Loads and validates a .vcp project from a content/file Uri with bounded reading.
     */
    suspend fun loadProjectResultFromUri(context: Context, uri: Uri): VcpLoadResult = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext VcpLoadResult.Error(VcpErrorReason.NOT_FOUND, "Cannot open selected project file.")
            val rawJson = stream.use { readUtf8Bounded(it, MAX_VCP_FILE_SIZE_BYTES) }
                ?: return@withContext VcpLoadResult.Error(VcpErrorReason.TOO_LARGE, "Selected project file exceeds 10 MB limit.")
            parseAndValidateVcpJson(rawJson)
        } catch (e: SecurityException) {
            Log.w(TAG, "Permission denied while reading .vcp URI: ${e.message}")
            VcpLoadResult.Error(VcpErrorReason.UNSAFE_PATH, "Permission denied for selected project file.")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read .vcp URI: ${e.message}")
            VcpLoadResult.Error(VcpErrorReason.IO_ERROR, "Unable to read selected project file.")
        }
    }

    /**
     * Loads a project from a Uri (e.g. from file picker intent). Returns null on validation/parse failure.
     */
    suspend fun loadProjectFromUri(context: Context, uri: Uri): VisionCutProjectData? = withContext(Dispatchers.IO) {
        when (val result = loadProjectResultFromUri(context, uri)) {
            is VcpLoadResult.Success -> result.project
            is VcpLoadResult.Error -> {
                Log.w(TAG, "Rejected .vcp URI: ${result.reason} (${result.message})")
                null
            }
        }
    }

    /**
     * Scans allowed VisionCutAI/Projects directories and lists valid saved .vcp projects.
     * Skips corrupted/incompatible files safely and deduplicates by project id (keeping newest).
     */
    suspend fun listSavedProjects(context: Context): List<VisionCutProjectData> = withContext(Dispatchers.IO) {
        val projectsList = mutableListOf<VisionCutProjectData>()
        val directories = getAllowedProjectsDirs(context)

        for (dir in directories) {
            if (dir.exists() && dir.isDirectory) {
                dir.listFiles { file ->
                    file.isFile && file.name.endsWith(VCP_EXTENSION, ignoreCase = true)
                }?.forEach { file ->
                    val project = loadProjectFromFile(file)
                    if (project != null) {
                        val canonicalPath = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                        projectsList.add(project.copy(filePath = canonicalPath))
                    }
                }
            }
        }

        projectsList
            .sortedByDescending { it.lastModifiedMs }
            .distinctBy { it.id.ifBlank { it.filePath } }
    }

    /**
     * Returns all valid canonical .vcp files across allowed directories matching the given project ID.
     */
    suspend fun findProjectFilesById(context: Context, projectId: String): List<File> = withContext(Dispatchers.IO) {
        if (projectId.isBlank()) return@withContext emptyList()
        val matched = mutableListOf<File>()
        for (dir in getAllowedProjectsDirs(context)) {
            if (dir.exists() && dir.isDirectory) {
                dir.listFiles { file ->
                    file.isFile && file.name.endsWith(VCP_EXTENSION, ignoreCase = true)
                }?.forEach { file ->
                    val project = loadProjectFromFile(file)
                    if (project != null && project.id == projectId) {
                        val canonical = runCatching { file.canonicalFile }.getOrDefault(file)
                        if (isAllowedProjectFilePath(context, canonical)) {
                            matched.add(canonical)
                        }
                    }
                }
            }
        }
        matched.distinctBy { it.path }
    }

    /**
     * Atomically renames an existing .vcp project in place without creating duplicate files.
     */
    suspend fun renameProject(
        context: Context,
        project: VisionCutProjectData,
        newName: String
    ): VisionCutProjectData = withContext(Dispatchers.IO) {
        val trimmedName = newName.trim()
        require(trimmedName.isNotEmpty()) { "Project name cannot be blank" }

        val existingFilePath = when {
            project.filePath.isNotBlank() && isAllowedProjectFilePath(context, File(project.filePath)) -> project.filePath
            project.id.isNotBlank() -> findProjectFilesById(context, project.id).firstOrNull()?.absolutePath.orEmpty()
            else -> ""
        }

        val savedFile = saveProject(
            context,
            project.copy(
                name = trimmedName,
                filePath = existingFilePath
            )
        )
        loadProjectFromFile(savedFile)?.copy(filePath = savedFile.absolutePath)
            ?: project.copy(name = trimmedName, filePath = savedFile.absolutePath, lastModifiedMs = System.currentTimeMillis())
    }

    /**
     * Creates a safe duplicate of an existing .vcp project with a new ID, fresh timestamps,
     * a new independent .vcp file, and an independent thumbnail path.
     */
    suspend fun duplicateProject(
        context: Context,
        project: VisionCutProjectData,
        newId: String = "vcp_${UUID.randomUUID().toString().take(12)}",
        newName: String = "${project.name.ifBlank { "VisionCut Project" }} Copy"
    ): VisionCutProjectData = withContext(Dispatchers.IO) {
        val trimmedName = newName.trim().ifBlank { "VisionCut Project Copy" }
        val now = System.currentTimeMillis()
        val copyCandidate = project.copy(
            id = newId,
            name = trimmedName,
            createdTimeMs = now,
            lastModifiedMs = now,
            filePath = "",
            thumbnailPath = ""
        )
        val savedFile = saveProject(context, copyCandidate)
        loadProjectFromFile(savedFile)?.copy(filePath = savedFile.absolutePath)
            ?: copyCandidate.copy(filePath = savedFile.absolutePath)
    }

    /**
     * Replaces a project's primary video URI and safely invalidates or regenerates its thumbnail
     * without deleting thumbnail files still referenced by other projects.
     * Preserves project ID, name, cuts, edits, and all other metadata.
     */
    suspend fun replacePrimaryVideoAndSave(
        context: Context,
        project: VisionCutProjectData,
        newVideoUri: String,
        newVideoName: String,
        newVideoDurationMs: Long = 0L,
        additionalReferencedThumbnailPaths: Set<String> = emptySet()
    ): VisionCutProjectData = withContext(Dispatchers.IO) {
        val oldThumbPath = project.thumbnailPath.trim()
        val oldThumbCanonical = if (oldThumbPath.isNotBlank()) {
            runCatching { File(oldThumbPath).canonicalPath }.getOrNull()
        } else null

        // Determine if any OTHER saved project or external record references the old thumbnail path
        val otherProjectThumbnails = listSavedProjects(context)
            .filter { it.id != project.id && it.thumbnailPath.isNotBlank() }
            .mapNotNullTo(mutableSetOf()) { runCatching { File(it.thumbnailPath).canonicalPath }.getOrNull() }
        additionalReferencedThumbnailPaths.forEach { path ->
            if (path.isNotBlank()) {
                runCatching { File(path).canonicalPath }.getOrNull()?.let { otherProjectThumbnails.add(it) }
            }
        }

        val isOldThumbShared = oldThumbCanonical != null && oldThumbCanonical in otherProjectThumbnails

        // Delete old thumbnail only when it is inside our thumbnails dir and NOT referenced by another project
        if (oldThumbPath.isNotBlank() && !isOldThumbShared) {
            val oldThumbFile = File(oldThumbPath)
            if (isAllowedThumbnailFilePath(context, oldThumbFile)) {
                val canonicalFile = runCatching { oldThumbFile.canonicalFile }.getOrNull()
                if (canonicalFile != null && canonicalFile.exists() && canonicalFile.isFile) {
                    canonicalFile.delete()
                }
            }
        }

        // Preserve project ID, title, edits, and metadata while updating primary media and clearing stale thumbnailPath
        val relinkedCandidate = project.copy(
            videoUri = newVideoUri,
            videoName = newVideoName,
            videoDurationMs = if (newVideoDurationMs > 0L) newVideoDurationMs else project.videoDurationMs,
            thumbnailPath = "",
            lastModifiedMs = System.currentTimeMillis()
        )

        val savedFile = if (isOldThumbShared) {
            // Avoid overwriting the shared thumbnail file if it happens to share the default thumb_<safeId>.jpg path
            saveMutex.withLock {
                val timestamp = System.currentTimeMillis()
                val normalizedId = relinkedCandidate.id.ifBlank { "vcp_${UUID.randomUUID().toString().take(12)}" }
                val normalizedName = relinkedCandidate.name.ifBlank { "VisionCut_Project" }
                val projectFile = resolveTargetProjectFile(
                    context,
                    relinkedCandidate.copy(id = normalizedId, name = normalizedName)
                )
                val safeThumbKey = sanitizeFileToken("${normalizedId}_$timestamp", UUID.randomUUID().toString().take(8), MAX_ID_LENGTH)
                val regeneratedThumb = if (newVideoUri.isNotBlank()) {
                    generateAndSaveThumbnail(context, safeThumbKey, newVideoUri) ?: ""
                } else ""

                val updatedProject = relinkedCandidate.copy(
                    version = CURRENT_SCHEMA_VERSION,
                    id = normalizedId,
                    name = normalizedName,
                    lastModifiedMs = timestamp,
                    filePath = projectFile.absolutePath,
                    thumbnailPath = regeneratedThumb
                )
                val jsonBytes = gson.toJson(updatedProject).toByteArray(Charsets.UTF_8)
                if (jsonBytes.size > MAX_VCP_FILE_SIZE_BYTES) {
                    throw IllegalStateException("Project file exceeds maximum allowed size (${MAX_VCP_FILE_SIZE_BYTES} bytes)")
                }
                writeFileAtomically(projectFile) { fos -> fos.write(jsonBytes) }
                projectFile
            }
        } else {
            saveProject(context, relinkedCandidate)
        }

        val canonicalSavedPath = runCatching { savedFile.canonicalPath }.getOrDefault(savedFile.absolutePath)
        loadProjectFromFile(savedFile)?.copy(filePath = canonicalSavedPath)
            ?: relinkedCandidate.copy(filePath = canonicalSavedPath)
    }

    /**
     * Extracts all media URI strings referenced by a VisionCutProjectData.
     */
    fun collectReferencedMediaUris(project: VisionCutProjectData): Set<String> {
        val uris = mutableSetOf<String>()
        if (project.videoUri.isNotBlank()) uris.add(project.videoUri.trim())
        if (project.musicUri.isNotBlank()) uris.add(project.musicUri.trim())
        project.music.forEach { track ->
            if (track.uri.isNotBlank()) uris.add(track.uri.trim())
        }
        if (project.bgRemover.replaceBgUri.isNotBlank()) {
            uris.add(project.bgRemover.replaceBgUri.trim())
        }
        if (project.pipOverlayUri.isNotBlank()) {
            uris.add(project.pipOverlayUri.trim())
        }
        if (project.freezeFrameUri.isNotBlank()) {
            uris.add(project.freezeFrameUri.trim())
        }
        project.motionTracking?.attachments?.forEach { att ->
            if (att.imageUri.isNotBlank()) uris.add(att.imageUri.trim())
        }
        project.audioStudio?.tracks?.forEach { track ->
            track.clips.forEach { clip ->
                if (clip.uri.isNotBlank()) uris.add(clip.uri.trim())
            }
        }
        project.cuts.forEach { cut ->
            cut.motionTracking?.attachments?.forEach { att ->
                if (att.imageUri.isNotBlank()) uris.add(att.imageUri.trim())
            }
            cut.audioStudio?.tracks?.forEach { track ->
                track.clips.forEach { clip ->
                    if (clip.uri.isNotBlank()) uris.add(clip.uri.trim())
                }
            }
        }
        project.multitrackState?.overlayClips?.forEach { ov ->
            if (ov.uri.isNotBlank()) uris.add(ov.uri.trim())
        }
        return uris
    }

    /**
     * Deletes a .vcp project file (plus any canonical sibling .vcp files for the same project id)
     * and associated thumbnail only after canonical path validation.
     */
    suspend fun deleteProject(context: Context, project: VisionCutProjectData): Boolean = withContext(Dispatchers.IO) {
        if (project.filePath.isNotBlank() && !isAllowedProjectFilePath(context, File(project.filePath))) {
            Log.w(TAG, "Refused to delete project file outside allowed directories")
            return@withContext false
        }

        var deleted = false
        if (project.filePath.isNotBlank()) {
            val file = File(project.filePath)
            val canonicalFile = runCatching { file.canonicalFile }.getOrNull()
            if (canonicalFile != null && isAllowedProjectFilePath(context, canonicalFile) &&
                canonicalFile.exists() && canonicalFile.isFile
            ) {
                if (canonicalFile.delete()) {
                    deleted = true
                }
            }
        }

        if (project.id.isNotBlank()) {
            findProjectFilesById(context, project.id).forEach { siblingFile ->
                if (siblingFile.exists() && siblingFile.isFile && siblingFile.delete()) {
                    deleted = true
                }
            }
        }

        if (project.thumbnailPath.isNotBlank()) {
            val thumbFile = File(project.thumbnailPath)
            if (isAllowedThumbnailFilePath(context, thumbFile)) {
                val canonicalThumb = runCatching { thumbFile.canonicalFile }.getOrNull()
                if (canonicalThumb != null && canonicalThumb.exists() && canonicalThumb.isFile) {
                    canonicalThumb.delete()
                }
            } else {
                Log.w(TAG, "Refused to delete thumbnail outside allowed thumbnails directory")
            }
        } else if (project.id.isNotBlank()) {
            val safeId = sanitizeFileToken(project.id, "", MAX_ID_LENGTH)
            if (safeId.isNotBlank()) {
                val defaultThumb = File(getThumbnailsDir(context), "thumb_${safeId}.jpg")
                if (isAllowedThumbnailFilePath(context, defaultThumb) && defaultThumb.exists() && defaultThumb.isFile) {
                    defaultThumb.delete()
                }
            }
        }
        deleted
    }

    /**
     * Generates a frame thumbnail bitmap from video URI and saves it atomically as JPEG.
     */
    private fun generateAndSaveThumbnail(context: Context, projectId: String, videoUriStr: String): String? {
        val retriever = MediaMetadataRetriever()
        return try {
            val uri = Uri.parse(videoUriStr)
            retriever.setDataSource(context, uri)
            val bitmap = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime

            if (bitmap != null) {
                val safeId = sanitizeFileToken(projectId, UUID.randomUUID().toString().take(8), MAX_ID_LENGTH)
                val thumbFile = File(getThumbnailsDir(context), "thumb_${safeId}.jpg")
                try {
                    writeFileAtomically(thumbFile) { fos ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, fos)
                    }
                } finally {
                    bitmap.recycle()
                }
                thumbFile.absolutePath
            } else null
        } catch (e: Exception) {
            Log.w(TAG, "Failed to generate project thumbnail: ${e.message}")
            null
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    /**
     * Resolves an actually existing local bundled/generated sample video URI, or returns "" if unavailable.
     * Never invents missing raw resource URIs or external network fallback URLs.
     */
    private fun resolveExistingDemoVideoUri(context: Context): String {
        return try {
            val sampleFile = SampleVideoProvider.getSampleVideoFile(context)
            if (sampleFile.exists() && sampleFile.isFile && sampleFile.length() > 0L) {
                Uri.fromFile(sampleFile).toString()
            } else {
                ""
            }
        } catch (e: Exception) {
            Log.w(TAG, "Local sample video unavailable: ${e.message}")
            ""
        }
    }

    /**
     * Helper to format timestamps for recent project cards.
     */
    fun formatLastEditedTime(timestampMs: Long): String {
        if (timestampMs <= 0) return "Just now"
        val diffMs = System.currentTimeMillis() - timestampMs
        val minutes = diffMs / (1000 * 60)
        val hours = minutes / 60
        val days = hours / 24

        return when {
            minutes < 2 -> "Just now"
            minutes < 60 -> "$minutes mins ago"
            hours < 24 -> "$hours hours ago"
            days == 1L -> "Yesterday"
            days < 7 -> "$days days ago"
            else -> SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(timestampMs))
        }
    }

    /**
     * Helper to create sample initial projects if none exist.
     * Uses real local sample video if available; otherwise leaves videoUri empty instead of broken raw/demo_video.
     */
    suspend fun createDemoProjectsIfEmpty(context: Context): List<VisionCutProjectData> = withContext(Dispatchers.IO) {
        val existing = listSavedProjects(context)
        if (existing.isNotEmpty()) return@withContext existing

        val demoVideoUri = resolveExistingDemoVideoUri(context)
        val now = System.currentTimeMillis()
        val demo1 = VisionCutProjectData(
            id = "demo_cyberpunk",
            name = "Cyberpunk Neo City Vlog",
            createdTimeMs = now - 7200000L,
            lastModifiedMs = now - 7200000L,
            videoUri = demoVideoUri,
            videoDurationMs = 165000L,
            playheadPositionMs = 12500L,
            speed = 1.0f,
            filePath = ""
        )
        val demo2 = VisionCutProjectData(
            id = "demo_sunset",
            name = "Golden Hour Cinematic Reel",
            createdTimeMs = now - 86400000L,
            lastModifiedMs = now - 86400000L,
            videoUri = demoVideoUri,
            videoDurationMs = 58000L,
            playheadPositionMs = 5000L,
            speed = 1.25f,
            filePath = ""
        )

        saveProject(context, demo1)
        saveProject(context, demo2)

        listSavedProjects(context)
    }
}
