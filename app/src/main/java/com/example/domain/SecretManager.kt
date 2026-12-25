package com.example.domain

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap

/**
 * Canonical SecretManager reading API keys and configuration from BuildConfig or
 * optional assets JSON files. Never logs secret values or raw exception payloads.
 */
object SecretManager {
    private const val TAG = "SecretManager"

    private const val FILE_GEMINI = "secrets_gemini.json"
    private const val FILE_VIDEO = "secrets_video.json"
    private const val FILE_PIXABAY = "secrets_pixabay.json"
    private const val FILE_PEXELS = "secrets_pexels.json"
    private const val FILE_FIREBASE = "secrets_firebase.json"

    private val cachedSecrets = ConcurrentHashMap<String, String>()

    private val QUERY_KEY_REGEX = Regex("([?&](?:key|api_key|apiKey|access_token|token)=)[^&\\s\"')]+", RegexOption.IGNORE_CASE)
    private val BEARER_REGEX = Regex("(Bearer\\s+)[A-Za-z0-9._\\-]+", RegexOption.IGNORE_CASE)
    private val HEADER_KEY_REGEX = Regex("((?:x-goog-api-key|xi-api-key)\\s*[:=]\\s*)[^\\s,\"';}]+", RegexOption.IGNORE_CASE)
    private val GOOGLE_KEY_PATTERN = Regex("AIza[0-9A-Za-z_\\-]{20,}")

    /**
     * Returns true when a secret candidate is blank or matches a known template placeholder.
     */
    fun isPlaceholder(value: String?): Boolean {
        val trimmed = value?.trim().orEmpty()
        return trimmed.isEmpty() ||
            trimmed.startsWith("PASTE_YOUR_", ignoreCase = true) ||
            trimmed.startsWith("YOUR_", ignoreCase = true) ||
            trimmed.startsWith("MY_", ignoreCase = true)
    }

    /**
     * Redacts API keys, bearer tokens, auth headers, and query-string credentials from
     * log lines, exception messages, and user-facing error text.
     */
    fun redactSensitive(message: String?, knownSecret: String? = null): String {
        if (message.isNullOrBlank()) return ""
        var sanitized = message
        if (!knownSecret.isNullOrBlank() && knownSecret.length >= 6) {
            sanitized = sanitized.replace(knownSecret, "[REDACTED]")
        }
        sanitized = QUERY_KEY_REGEX.replace(sanitized, "$1[REDACTED]")
        sanitized = BEARER_REGEX.replace(sanitized, "$1[REDACTED]")
        sanitized = HEADER_KEY_REGEX.replace(sanitized, "$1[REDACTED]")
        sanitized = GOOGLE_KEY_PATTERN.replace(sanitized, "[REDACTED]")
        return sanitized
    }

    /**
     * Clears in-memory cached secret values.
     */
    fun clearCache() {
        cachedSecrets.clear()
    }

    /**
     * Reads a key from an asset JSON file.
     * Returns null if file is missing, empty, or contains a default placeholder.
     */
    fun getSecret(context: Context, fileName: String, jsonKey: String): String? {
        val cacheKey = "$fileName:$jsonKey"
        cachedSecrets[cacheKey]?.let { return it }

        return try {
            val jsonString = context.assets.open(fileName).use { inputStream ->
                BufferedReader(InputStreamReader(inputStream)).use { reader ->
                    reader.readText()
                }
            }
            val jsonObject = JSONObject(jsonString)
            if (jsonObject.has(jsonKey)) {
                val value = jsonObject.getString(jsonKey).trim()
                if (!isPlaceholder(value)) {
                    cachedSecrets[cacheKey] = value
                    value
                } else {
                    null
                }
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Secret unavailable in assets/$fileName (${e::class.java.simpleName})")
            null
        }
    }

    /**
     * Returns the Video AI Provider API Key.
     * Checks BuildConfig first, then secrets_video.json, then falls back to secrets_gemini.json.
     */
    fun getVideoApiKey(context: Context): String? {
        try {
            val buildConfigKey = com.example.BuildConfig.GEMINI_API_KEY
            if (!isPlaceholder(buildConfigKey)) {
                return buildConfigKey
            }
            val googleApiKey = com.example.BuildConfig.GOOGLE_API_KEY
            if (!isPlaceholder(googleApiKey)) {
                return googleApiKey
            }
        } catch (_: Exception) {}

        return getSecret(context, FILE_VIDEO, "video_api_key")
            ?: getGeminiApiKey(context)
    }

    /**
     * Returns the Gemini API Key from BuildConfig or secrets_gemini.json.
     */
    fun getGeminiApiKey(context: Context): String? {
        try {
            val buildConfigKey = com.example.BuildConfig.GEMINI_API_KEY
            if (!isPlaceholder(buildConfigKey)) {
                return buildConfigKey
            }
            val googleApiKey = com.example.BuildConfig.GOOGLE_API_KEY
            if (!isPlaceholder(googleApiKey)) {
                return googleApiKey
            }
        } catch (_: Exception) {}

        return getSecret(context, FILE_GEMINI, "gemini_api_key")
    }

    /**
     * Returns the Pixabay API Key from secrets_pixabay.json.
     */
    fun getPixabayApiKey(context: Context): String? {
        return getSecret(context, FILE_PIXABAY, "pixabay_api_key")
    }

    /**
     * Returns the Pexels API Key from secrets_pexels.json.
     */
    fun getPexelsApiKey(context: Context): String? {
        return getSecret(context, FILE_PEXELS, "pexels_api_key")
    }

    /**
     * Returns the Firebase Config from secrets_firebase.json.
     */
    fun getFirebaseConfig(context: Context): String? {
        return getSecret(context, FILE_FIREBASE, "firebase_config")
    }

    /**
     * Checks if a valid key is provided for the given service.
     */
    fun hasValidKey(context: Context, service: ApiService): Boolean {
        return when (service) {
            ApiService.GEMINI -> !getGeminiApiKey(context).isNullOrBlank()
            ApiService.VIDEO -> !getVideoApiKey(context).isNullOrBlank()
            ApiService.PIXABAY -> !getPixabayApiKey(context).isNullOrBlank()
            ApiService.PEXELS -> !getPexelsApiKey(context).isNullOrBlank()
            ApiService.FIREBASE -> !getFirebaseConfig(context).isNullOrBlank()
        }
    }

    enum class ApiService {
        GEMINI,
        VIDEO,
        PIXABAY,
        PEXELS,
        FIREBASE
    }
}
