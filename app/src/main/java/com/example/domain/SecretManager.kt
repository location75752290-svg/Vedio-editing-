package com.example.domain

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * SecretManager reads API keys and configuration safely from assets JSON files.
 * It provides fallback mechanisms and runtime checks to ensure safe execution.
 */
object SecretManager {
    private const val TAG = "SecretManager"

    private const val FILE_GEMINI = "secrets_gemini.json"
    private const val FILE_VIDEO = "secrets_video.json"
    private const val FILE_PIXABAY = "secrets_pixabay.json"
    private const val FILE_PEXELS = "secrets_pexels.json"
    private const val FILE_FIREBASE = "secrets_firebase.json"

    private val cachedSecrets = mutableMapOf<String, String>()

    /**
     * Reads a key from an asset JSON file.
     * Returns null if file is missing, empty, or contains default placeholder.
     */
    fun getSecret(context: Context, fileName: String, jsonKey: String): String? {
        val cacheKey = "$fileName:$jsonKey"
        if (cachedSecrets.containsKey(cacheKey)) {
            return cachedSecrets[cacheKey]
        }

        return try {
            val jsonString = context.assets.open(fileName).use { inputStream ->
                BufferedReader(InputStreamReader(inputStream)).use { reader ->
                    reader.readText()
                }
            }
            val jsonObject = JSONObject(jsonString)
            if (jsonObject.has(jsonKey)) {
                val value = jsonObject.getString(jsonKey).trim()
                if (value.isNotEmpty() && !value.startsWith("PASTE_YOUR_") && !value.startsWith("YOUR_") && !value.startsWith("MY_")) {
                    cachedSecrets[cacheKey] = value
                    value
                } else {
                    null
                }
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not load secret from assets/$fileName: ${e.message}")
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
            if (buildConfigKey.isNotBlank() && !buildConfigKey.startsWith("MY_") && !buildConfigKey.startsWith("PASTE_YOUR_") && !buildConfigKey.startsWith("YOUR_")) {
                return buildConfigKey
            }
            val googleApiKey = com.example.BuildConfig.GOOGLE_API_KEY
            if (googleApiKey.isNotBlank() && !googleApiKey.startsWith("MY_") && !googleApiKey.startsWith("PASTE_YOUR_") && !googleApiKey.startsWith("YOUR_")) {
                return googleApiKey
            }
        } catch (_: Exception) {}

        return getSecret(context, FILE_VIDEO, "video_api_key")
            ?: getGeminiApiKey(context)
    }

    /**
     * Returns the Gemini API Key from BuildConfig or secrets_gemini.json
     */
    fun getGeminiApiKey(context: Context): String? {
        try {
            val buildConfigKey = com.example.BuildConfig.GEMINI_API_KEY
            if (buildConfigKey.isNotBlank() && !buildConfigKey.startsWith("MY_") && !buildConfigKey.startsWith("PASTE_YOUR_") && !buildConfigKey.startsWith("YOUR_")) {
                return buildConfigKey
            }
            val googleApiKey = com.example.BuildConfig.GOOGLE_API_KEY
            if (googleApiKey.isNotBlank() && !googleApiKey.startsWith("MY_") && !googleApiKey.startsWith("PASTE_YOUR_") && !googleApiKey.startsWith("YOUR_")) {
                return googleApiKey
            }
        } catch (_: Exception) {}

        return getSecret(context, FILE_GEMINI, "gemini_api_key")
    }

    /**
     * Returns the Pixabay API Key from secrets_pixabay.json
     */
    fun getPixabayApiKey(context: Context): String? {
        return getSecret(context, FILE_PIXABAY, "pixabay_api_key")
    }

    /**
     * Returns the Pexels API Key from secrets_pexels.json
     */
    fun getPexelsApiKey(context: Context): String? {
        return getSecret(context, FILE_PEXELS, "pexels_api_key")
    }

    /**
     * Returns the Firebase Config from secrets_firebase.json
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
