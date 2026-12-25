package com.visioncut.domain

import android.content.Context
import com.example.domain.SecretManager as CanonicalSecretManager

/**
 * Compatibility delegate to com.example.domain.SecretManager.
 * Preserves assets-only lookup semantics for existing callers in com.visioncut.domain.
 */
object SecretManager {
    private const val FILE_GEMINI = "secrets_gemini.json"
    private const val FILE_PIXABAY = "secrets_pixabay.json"
    private const val FILE_PEXELS = "secrets_pexels.json"
    private const val FILE_FIREBASE = "secrets_firebase.json"

    fun getSecret(context: Context, fileName: String, jsonKey: String): String? {
        return CanonicalSecretManager.getSecret(context, fileName, jsonKey)
    }

    fun getGeminiApiKey(context: Context): String? {
        return getSecret(context, FILE_GEMINI, "gemini_api_key")
    }

    fun getPixabayApiKey(context: Context): String? {
        return getSecret(context, FILE_PIXABAY, "pixabay_api_key")
    }

    fun getPexelsApiKey(context: Context): String? {
        return getSecret(context, FILE_PEXELS, "pexels_api_key")
    }

    fun getFirebaseConfig(context: Context): String? {
        return getSecret(context, FILE_FIREBASE, "firebase_config")
    }
}
