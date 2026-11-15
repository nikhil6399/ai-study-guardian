package com.studyguardian.ai.ai

import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

enum class AiProviderErrorType {
    NONE,
    MISSING_KEY,
    INVALID_KEY,
    QUOTA_EXHAUSTED,
    RATE_LIMITED,
    MODEL_UNAVAILABLE,
    NETWORK_ERROR,
    UNKNOWN
}

data class AiConnectionTestResult(
    val isSuccess: Boolean,
    val selectedModel: String? = null,
    val availableModels: List<String> = emptyList(),
    val errorType: AiProviderErrorType = AiProviderErrorType.NONE,
    val message: String
)

data class AiJsonGenerationResult(
    val isSuccess: Boolean,
    val jsonText: String? = null,
    val modelUsed: String? = null,
    val errorType: AiProviderErrorType = AiProviderErrorType.NONE,
    val errorMessage: String? = null
)

sealed interface AiProviderStreamEvent {
    data class Delta(val chunkText: String) : AiProviderStreamEvent
    data class Completed(val modelUsed: String) : AiProviderStreamEvent
    data class Failed(
        val errorType: AiProviderErrorType,
        val message: String
    ) : AiProviderStreamEvent
}

/**
 * Expandable AI Provider abstraction so future providers (e.g. OpenAI, Anthropic)
 * can be registered alongside Google Gemini without changing feature ViewModels or UI.
 */
interface AiProvider {
    val id: String
    val displayName: String
    val getApiKeyUrl: String
    val pricingDocsUrl: String

    suspend fun testConnection(apiKey: String): AiConnectionTestResult

    suspend fun generateJson(
        apiKey: String,
        prompt: String,
        preferredModel: String? = null,
        responseSchemaJson: JSONObject? = null,
        timeoutMs: Long = 60_000L
    ): AiJsonGenerationResult

    fun streamText(
        apiKey: String,
        prompt: String,
        preferredModel: String? = null
    ): Flow<AiProviderStreamEvent>
}

object AiProviderRegistry {
    private val providers: Map<String, AiProvider> = mapOf(
        GeminiByokProvider.PROVIDER_ID to GeminiByokProvider()
    )

    fun getProvider(id: String = GeminiByokProvider.PROVIDER_ID): AiProvider =
        providers[id] ?: providers.getValue(GeminiByokProvider.PROVIDER_ID)

    fun listProviders(): List<AiProvider> = providers.values.toList()
}
