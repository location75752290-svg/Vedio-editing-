package com.example.moralstoryreel.data

import com.example.BuildConfig
import com.example.domain.SecretManager as CanonicalSecretManager

object SecretManager {
    fun getGeminiApiKey(): String {
        return BuildConfig.GEMINI_API_KEY
    }

    fun hasValidApiKey(): Boolean {
        return !CanonicalSecretManager.isPlaceholder(getGeminiApiKey())
    }
}
