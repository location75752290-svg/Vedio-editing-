package com.example.engine

import android.content.Context
import android.util.Log
import com.example.domain.SecretManager
import com.example.domain.model.ProviderCapabilityMatrix
import com.example.domain.model.ProviderCapabilityProfile
import com.example.domain.model.ScriptAnalysisData
import com.example.domain.model.TtvAspectRatio
import com.example.domain.model.TtvCharacter
import com.example.domain.model.VideoPromptCategory
import com.example.domain.model.VideoVisualStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * RealTextGenerationProvider:
 * Production LLM text provider interfacing with Google Gemini 2.5 Flash / Pro,
 * performing script analysis, narrative expansion, shot direction, and real health diagnostics.
 */
class RealTextGenerationProvider(
    private val context: Context
) : TextGenerationProvider {

    override val providerName: String = "Google Gemini 2.5 Flash (Script Director)"
    override val providerId: String = "gemini_multimodal"
    override var errorDetails: String? = null

    private val delegate = GeminiTextGenerationProvider(context)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    override fun isConfigured(): Boolean {
        val apiKey = SecretManager.getGeminiApiKey(context)
            ?: SecretManager.getSecret(context, "secrets_gemini.json", "gemini_api_key")
        return !apiKey.isNullOrBlank()
    }

    override fun isAvailable(): Boolean = isConfigured() && delegate.isAvailable()

    override fun getStatus(): ProviderStatus = delegate.getStatus()

    fun capabilities(): ProviderCapabilityProfile {
        return ProviderCapabilityMatrix.getProfile(providerId)
    }

    suspend fun checkHealth(): ProviderHealthStatus = withContext(Dispatchers.IO) {
        val apiKey = SecretManager.getGeminiApiKey(context)
            ?: SecretManager.getSecret(context, "secrets_gemini.json", "gemini_api_key")

        if (apiKey.isNullOrBlank()) {
            return@withContext ProviderHealthStatus.NOT_CONFIGURED
        }

        try {
            val probeUrl = "https://generativelanguage.googleapis.com/v1beta/models"
            val request = Request.Builder()
                .url(probeUrl)
                .header("x-goog-api-key", apiKey)
                .get()
                .build()

            httpClient.newCall(request).execute().use { resp ->
                when (resp.code) {
                    200 -> ProviderHealthStatus.CONNECTED
                    401, 403 -> ProviderHealthStatus.AUTHENTICATION_ERROR
                    429 -> ProviderHealthStatus.QUOTA_ERROR
                    in 500..599 -> ProviderHealthStatus.UNAVAILABLE
                    else -> ProviderHealthStatus.UNAVAILABLE
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "Text provider network probe failure: ${SecretManager.redactSensitive(e.localizedMessage, apiKey)}")
            ProviderHealthStatus.NETWORK_ERROR
        } catch (e: Exception) {
            Log.w(TAG, "Text provider health check error: ${SecretManager.redactSensitive(e.localizedMessage, apiKey)}")
            ProviderHealthStatus.UNAVAILABLE
        }
    }

    override suspend fun analyzeScriptAndGenerateScenes(
        prompt: String,
        category: VideoPromptCategory,
        visualStyle: VideoVisualStyle,
        characters: List<TtvCharacter>,
        aspectRatio: TtvAspectRatio,
        onProgress: (step: String, percent: Int) -> Unit
    ): ProviderResult<ScriptAnalysisData> {
        return delegate.analyzeScriptAndGenerateScenes(prompt, category, visualStyle, characters, aspectRatio, onProgress)
    }

    override suspend fun enhancePrompt(
        rawPrompt: String,
        style: VideoVisualStyle,
        category: VideoPromptCategory
    ): ProviderResult<String> {
        return delegate.enhancePrompt(rawPrompt, style, category)
    }

    override fun cancel() { delegate.cancel() }
    override fun retry() {
        errorDetails = null
        delegate.retry()
    }

    companion object {
        private const val TAG = "RealTextGenProvider"
    }
}
