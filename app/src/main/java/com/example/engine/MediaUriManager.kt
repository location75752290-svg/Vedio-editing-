package com.example.engine

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.webkit.MimeTypeMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.util.UUID

enum class MediaUriStatus {
    ACCESSIBLE,
    PERMISSION_REVOKED,
    NOT_FOUND,
    INVALID_URI,
    EMPTY
}

data class MediaUriValidationResult(
    val status: MediaUriStatus,
    val uriString: String,
    val message: String
) {
    val isAccessible: Boolean get() = status == MediaUriStatus.ACCESSIBLE
}

data class MediaPersistResult(
    val effectiveUri: Uri,
    val isPersisted: Boolean,
    val copiedToAppStorage: Boolean,
    val warningMessage: String? = null
)

data class MediaMetadataInfo(
    val displayName: String? = null,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val mimeType: String? = null
)

/**
 * Centralized helper for SAF persistent URI permissions, size-checked app-private fallback copying,
 * media URI accessibility validation, and real metadata probing.
 */
object MediaUriManager {

    private const val TAG = "MediaUriManager"
    const val APP_MEDIA_DIR_NAME = "Documents/VisionCutAI/Media"
    const val MAX_IMPORT_COPY_BYTES = 250L * 1024L * 1024L // 250 MB
    private const val MIN_FREE_SPACE_BUFFER_BYTES = 50L * 1024L * 1024L // 50 MB
    private const val COPY_BUFFER_BYTES = 64 * 1024

    private val UNSAFE_TOKEN_REGEX = Regex("[^a-zA-Z0-9._\\-]")

    /**
     * Attempts to persist read permission for a SAF content URI.
     * Never fakes success: returns true only when takePersistableUriPermission succeeds without error.
     */
    fun tryTakePersistableReadPermission(context: Context, uri: Uri): Boolean {
        if (!ContentResolver.SCHEME_CONTENT.equals(uri.scheme, ignoreCase = true)) {
            return false
        }
        return try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Persistable read permission unavailable (SecurityException): ${e.message}")
            false
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Persistable read permission rejected (IllegalArgumentException): ${e.message}")
            false
        } catch (e: UnsupportedOperationException) {
            Log.w(TAG, "Persistable read permission unsupported: ${e.message}")
            false
        } catch (e: Exception) {
            Log.w(TAG, "Persistable read permission failed: ${e.message}")
            false
        }
    }

    /**
     * Persists a picked media URI via SAF takePersistableUriPermission().
     * If persistent permission is unavailable for a content:// URI, attempts a size-checked,
     * free-space-checked atomic copy into app-private storage.
     */
    suspend fun persistOrCopyMediaUri(
        context: Context,
        uri: Uri,
        preferredSubdir: String = "imported",
        maxCopyBytes: Long = MAX_IMPORT_COPY_BYTES
    ): MediaPersistResult = persistOrCopyMediaUriInternal(
        context = context,
        uri = uri,
        preferredSubdir = preferredSubdir,
        maxCopyBytes = maxCopyBytes,
        persistPermission = ::tryTakePersistableReadPermission
    )

    internal suspend fun persistOrCopyMediaUriInternal(
        context: Context,
        uri: Uri,
        preferredSubdir: String = "imported",
        maxCopyBytes: Long = MAX_IMPORT_COPY_BYTES,
        persistPermission: (Context, Uri) -> Boolean
    ): MediaPersistResult = withContext(Dispatchers.IO) {
        val scheme = uri.scheme?.lowercase().orEmpty()
        when (scheme) {
            ContentResolver.SCHEME_CONTENT -> {
                if (persistPermission(context, uri)) {
                    return@withContext MediaPersistResult(
                        effectiveUri = uri,
                        isPersisted = true,
                        copiedToAppStorage = false,
                        warningMessage = null
                    )
                }

                // Fallback: size-checked copy into app-private storage
                copyContentUriToAppStorage(context, uri, preferredSubdir, maxCopyBytes)
            }

            ContentResolver.SCHEME_FILE -> {
                val check = validateMediaUri(context, uri.toString())
                MediaPersistResult(
                    effectiveUri = uri,
                    isPersisted = check.isAccessible,
                    copiedToAppStorage = false,
                    warningMessage = if (check.isAccessible) null else check.message
                )
            }

            else -> MediaPersistResult(
                effectiveUri = uri,
                isPersisted = false,
                copiedToAppStorage = false,
                warningMessage = "Unsupported media URI scheme; access cannot be persisted."
            )
        }
    }

    private fun copyContentUriToAppStorage(
        context: Context,
        uri: Uri,
        preferredSubdir: String,
        maxCopyBytes: Long
    ): MediaPersistResult {
        val safeSubdir = preferredSubdir.replace(UNSAFE_TOKEN_REGEX, "_").ifBlank { "imported" }
        val targetDir = File(context.filesDir, "$APP_MEDIA_DIR_NAME/$safeSubdir")
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            return MediaPersistResult(
                effectiveUri = uri,
                isPersisted = false,
                copiedToAppStorage = false,
                warningMessage = "Persistent permission unavailable and app media folder could not be created."
            )
        }

        val queriedSize = queryOpenableSize(context, uri)
        if (queriedSize != null && queriedSize > maxCopyBytes) {
            return MediaPersistResult(
                effectiveUri = uri,
                isPersisted = false,
                copiedToAppStorage = false,
                warningMessage = "Persistent permission unavailable and file exceeds the ${maxCopyBytes / (1024 * 1024)} MB local copy limit. You may need to relink it after restart."
            )
        }

        val usableBytes = targetDir.usableSpace
        val requiredBytes = (queriedSize ?: 0L).coerceAtLeast(0L) + MIN_FREE_SPACE_BUFFER_BYTES
        if (usableBytes in 1 until requiredBytes) {
            return MediaPersistResult(
                effectiveUri = uri,
                isPersisted = false,
                copiedToAppStorage = false,
                warningMessage = "Persistent permission unavailable and insufficient storage for a local copy. You may need to relink it after restart."
            )
        }

        val fileName = buildSafeCopiedFileName(context, uri)
        val destFile = File(targetDir, fileName)
        val tempFile = File(targetDir, ".${fileName}.${UUID.randomUUID()}.tmp")

        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: return MediaPersistResult(
                    effectiveUri = uri,
                    isPersisted = false,
                    copiedToAppStorage = false,
                    warningMessage = "Persistent permission unavailable and media stream could not be opened."
                )

            var totalBytes = 0L
            inputStream.use { input ->
                FileOutputStream(tempFile).use { fos ->
                    val buffer = ByteArray(COPY_BUFFER_BYTES)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        totalBytes += read
                        if (totalBytes > maxCopyBytes) {
                            throw IllegalStateException("EXCEEDS_MAX_COPY_BYTES")
                        }
                        fos.write(buffer, 0, read)
                    }
                    fos.flush()
                    fos.fd.sync()
                }
            }

            if (totalBytes <= 0L || !tempFile.exists() || tempFile.length() <= 0L) {
                throw IllegalStateException("EMPTY_COPY")
            }

            if (!tempFile.renameTo(destFile)) {
                throw IllegalStateException("RENAME_FAILED")
            }

            MediaPersistResult(
                effectiveUri = Uri.fromFile(destFile),
                isPersisted = true,
                copiedToAppStorage = true,
                warningMessage = "Saved a local copy so this media keeps working after restart."
            )
        } catch (e: SecurityException) {
            Log.w(TAG, "Copy fallback denied (SecurityException): ${e.message}")
            MediaPersistResult(
                effectiveUri = uri,
                isPersisted = false,
                copiedToAppStorage = false,
                warningMessage = "Permission denied while copying media. You may need to relink it after restart."
            )
        } catch (e: IllegalStateException) {
            val msg = when (e.message) {
                "EXCEEDS_MAX_COPY_BYTES" -> "Persistent permission unavailable and file exceeds the ${maxCopyBytes / (1024 * 1024)} MB local copy limit. You may need to relink it after restart."
                "EMPTY_COPY" -> "Selected media file was empty and could not be copied locally."
                else -> "Could not finalize local media copy. You may need to relink it after restart."
            }
            Log.w(TAG, "Copy fallback stopped: ${e.message}")
            MediaPersistResult(
                effectiveUri = uri,
                isPersisted = false,
                copiedToAppStorage = false,
                warningMessage = msg
            )
        } catch (e: Exception) {
            Log.w(TAG, "Copy fallback failed: ${e.message}")
            MediaPersistResult(
                effectiveUri = uri,
                isPersisted = false,
                copiedToAppStorage = false,
                warningMessage = "Persistent permission unavailable and local copy failed. You may need to relink it after restart."
            )
        } finally {
            if (tempFile.exists()) {
                tempFile.delete()
            }
        }
    }

    private fun buildSafeCopiedFileName(context: Context, uri: Uri): String {
        val rawName = queryDisplayName(context, uri)
            ?.replace(UNSAFE_TOKEN_REGEX, "_")
            ?.trim('_', '.')
            .orEmpty()
        val extFromName = rawName.substringAfterLast('.', "").takeIf { it.isNotBlank() && it.length <= 6 }
        val extFromMime = runCatching {
            val mime = context.contentResolver.getType(uri)
            if (mime != null) MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) else null
        }.getOrNull()
        val ext = extFromName ?: extFromMime ?: "bin"
        val base = rawName.substringBeforeLast('.').ifBlank { "media" }.take(32)
        return "${base}_${UUID.randomUUID().toString().take(8)}.$ext"
    }

    /**
     * Validates that a URI string is well-formed and currently readable.
     * Explicitly treats null AssetFileDescriptor as NOT_FOUND.
     */
    suspend fun validateMediaUri(
        context: Context,
        uriString: String?
    ): MediaUriValidationResult = withContext(Dispatchers.IO) {
        val trimmed = uriString?.trim().orEmpty()
        if (trimmed.isBlank()) {
            return@withContext MediaUriValidationResult(
                status = MediaUriStatus.EMPTY,
                uriString = "",
                message = "No media URI provided."
            )
        }

        val uri = try {
            Uri.parse(trimmed)
        } catch (e: Exception) {
            return@withContext MediaUriValidationResult(
                status = MediaUriStatus.INVALID_URI,
                uriString = trimmed,
                message = "Media URI could not be parsed."
            )
        }

        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme.isBlank()) {
            return@withContext MediaUriValidationResult(
                status = MediaUriStatus.INVALID_URI,
                uriString = trimmed,
                message = "Media URI is missing a scheme."
            )
        }

        return@withContext when (scheme) {
            ContentResolver.SCHEME_FILE -> {
                val path = uri.path.orEmpty()
                if (path.isBlank()) {
                    MediaUriValidationResult(MediaUriStatus.INVALID_URI, trimmed, "File URI has an empty path.")
                } else {
                    val file = File(path)
                    when {
                        !file.exists() || !file.isFile ->
                            MediaUriValidationResult(MediaUriStatus.NOT_FOUND, trimmed, "Media file was moved or deleted.")
                        !file.canRead() ->
                            MediaUriValidationResult(MediaUriStatus.PERMISSION_REVOKED, trimmed, "Read permission denied for media file.")
                        file.length() <= 0L ->
                            MediaUriValidationResult(MediaUriStatus.NOT_FOUND, trimmed, "Media file is empty (0 bytes).")
                        else ->
                            MediaUriValidationResult(MediaUriStatus.ACCESSIBLE, trimmed, "Accessible.")
                    }
                }
            }

            ContentResolver.SCHEME_CONTENT,
            ContentResolver.SCHEME_ANDROID_RESOURCE -> {
                try {
                    val afd = context.contentResolver.openAssetFileDescriptor(uri, "r")
                    if (afd == null) {
                        MediaUriValidationResult(
                            MediaUriStatus.NOT_FOUND,
                            trimmed,
                            "Media file could not be opened (empty descriptor)."
                        )
                    } else {
                        afd.use {
                            MediaUriValidationResult(MediaUriStatus.ACCESSIBLE, trimmed, "Accessible.")
                        }
                    }
                } catch (e: SecurityException) {
                    Log.w(TAG, "Media URI permission revoked (SecurityException)")
                    MediaUriValidationResult(
                        MediaUriStatus.PERMISSION_REVOKED,
                        trimmed,
                        "Permission to access this media file has expired. Please relink it."
                    )
                } catch (e: FileNotFoundException) {
                    MediaUriValidationResult(
                        MediaUriStatus.NOT_FOUND,
                        trimmed,
                        "Media file could not be found. It may have been moved or deleted."
                    )
                } catch (e: IllegalArgumentException) {
                    MediaUriValidationResult(
                        MediaUriStatus.INVALID_URI,
                        trimmed,
                        "Media URI is invalid or no longer supported."
                    )
                } catch (e: UnsupportedOperationException) {
                    MediaUriValidationResult(
                        MediaUriStatus.INVALID_URI,
                        trimmed,
                        "Media provider does not support reading this URI."
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Media URI validation error: ${e.message}")
                    MediaUriValidationResult(
                        MediaUriStatus.NOT_FOUND,
                        trimmed,
                        "Unable to access media file."
                    )
                }
            }

            "http", "https" -> {
                if (uri.host.isNullOrBlank()) {
                    MediaUriValidationResult(MediaUriStatus.INVALID_URI, trimmed, "Remote media URL has no host.")
                } else {
                    MediaUriValidationResult(MediaUriStatus.ACCESSIBLE, trimmed, "Remote URL syntax valid.")
                }
            }

            else -> MediaUriValidationResult(
                MediaUriStatus.INVALID_URI,
                trimmed,
                "Unsupported media URI scheme: $scheme"
            )
        }
    }

    /**
     * Probes real display name, file size, MIME type, duration, and dimensions.
     * Returns 0L / 0 / null for unavailable values rather than fabricating hardcoded metadata.
     */
    suspend fun probeMediaMetadata(
        context: Context,
        uri: Uri
    ): MediaMetadataInfo = withContext(Dispatchers.IO) {
        val scheme = uri.scheme?.lowercase().orEmpty()
        var displayName: String? = null
        var sizeBytes = 0L
        var mimeType: String? = null
        var durationMs = 0L
        var width = 0
        var height = 0

        if (scheme == ContentResolver.SCHEME_FILE) {
            val file = uri.path?.let { File(it) }
            if (file != null && file.exists() && file.isFile) {
                displayName = file.name
                sizeBytes = file.length().coerceAtLeast(0L)
                val ext = file.extension.lowercase()
                if (ext.isNotBlank()) {
                    mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                }
            }
        } else if (scheme == ContentResolver.SCHEME_CONTENT) {
            displayName = queryDisplayName(context, uri)
            sizeBytes = (queryOpenableSize(context, uri) ?: 0L).coerceAtLeast(0L)
            mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        }

        if (scheme == ContentResolver.SCHEME_CONTENT ||
            scheme == ContentResolver.SCHEME_FILE ||
            scheme == ContentResolver.SCHEME_ANDROID_RESOURCE
        ) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            } catch (e: Exception) {
                Log.w(TAG, "MediaMetadataRetriever probe unavailable: ${e.message}")
            } finally {
                try { retriever.release() } catch (_: Exception) {}
            }
        }

        MediaMetadataInfo(
            displayName = displayName,
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            width = width,
            height = height,
            mimeType = mimeType
        )
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getString(idx) else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun queryOpenableSize(context: Context, uri: Uri): Long? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx).takeIf { it >= 0L } else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Resolves a canonical File inside the app-private copied media directory
     * (filesDir/Documents/VisionCutAI/Media) if and only if the URI points to such a copy.
     * Excludes content:// URIs, remote URLs, and bundled demo assets.
     */
    internal fun resolveAppPrivateCopiedMediaFile(context: Context, uriString: String?): File? {
        val trimmed = uriString?.trim().orEmpty()
        if (trimmed.isBlank()) return null

        val candidateFile = when {
            trimmed.startsWith("file://", ignoreCase = true) -> {
                val parsedPath = runCatching { Uri.parse(trimmed).path }.getOrNull()
                if (parsedPath.isNullOrBlank()) return null
                File(parsedPath)
            }
            trimmed.contains("://") -> return null
            trimmed.startsWith("/") -> File(trimmed)
            else -> return null
        }

        val mediaBaseDir = File(context.filesDir, APP_MEDIA_DIR_NAME)
        val demoSampleCanonical = runCatching {
            File(context.filesDir, "visioncut_demo_sample.mp4").canonicalPath
        }.getOrNull()

        return try {
            val baseCanonical = mediaBaseDir.canonicalPath
            val basePrefix = if (baseCanonical.endsWith(File.separator)) baseCanonical else baseCanonical + File.separator
            val candidateCanonicalFile = candidateFile.canonicalFile
            val candidateCanonical = candidateCanonicalFile.path
            if (!candidateCanonical.startsWith(basePrefix)) return null
            if (demoSampleCanonical != null && candidateCanonical == demoSampleCanonical) return null
            candidateCanonicalFile
        } catch (e: Exception) {
            Log.w(TAG, "Failed canonical check for copied media path: ${e.message}")
            null
        }
    }

    /**
     * Returns true if uriString refers to a file copied into app-private copied media storage.
     */
    fun isAppPrivateCopiedMediaUri(context: Context, uriString: String?): Boolean {
        return resolveAppPrivateCopiedMediaFile(context, uriString) != null
    }

    /**
     * Deletes app-private copied media files in candidateUriStrings ONLY when:
     * 1. The file sits canonically inside filesDir/Documents/VisionCutAI/Media,
     * 2. It is NOT the bundled demo sample video or a user content:// URI, and
     * 3. Zero remaining projects in activeReferencedUriStrings reference it.
     */
    suspend fun deleteUnusedAppCopiedMedia(
        context: Context,
        candidateUriStrings: Set<String>,
        activeReferencedUriStrings: Set<String>
    ): Int = withContext(Dispatchers.IO) {
        if (candidateUriStrings.isEmpty()) return@withContext 0

        val activeCanonicalPaths = activeReferencedUriStrings.mapNotNullTo(mutableSetOf()) { uriStr ->
            resolveAppPrivateCopiedMediaFile(context, uriStr)?.path
        }

        var deletedCount = 0
        val mediaBaseCanonical = runCatching {
            File(context.filesDir, APP_MEDIA_DIR_NAME).canonicalPath
        }.getOrNull()

        for (candidate in candidateUriStrings) {
            val copiedFile = resolveAppPrivateCopiedMediaFile(context, candidate) ?: continue
            if (copiedFile.path in activeCanonicalPaths) continue
            if (copiedFile.exists() && copiedFile.isFile && copiedFile.delete()) {
                deletedCount++
                val parent = copiedFile.parentFile
                if (parent != null && mediaBaseCanonical != null) {
                    val parentCanonical = runCatching { parent.canonicalPath }.getOrNull()
                    if (parentCanonical != null && parentCanonical != mediaBaseCanonical &&
                        parentCanonical.startsWith("$mediaBaseCanonical${File.separator}") &&
                        parent.listFiles().isNullOrEmpty()
                    ) {
                        parent.delete()
                    }
                }
            }
        }
        deletedCount
    }
}

