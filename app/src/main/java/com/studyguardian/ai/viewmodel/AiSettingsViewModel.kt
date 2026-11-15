package com.studyguardian.ai.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studyguardian.ai.ai.AiConnectionTestResult
import com.studyguardian.ai.ai.AiProvider
import com.studyguardian.ai.ai.AiProviderErrorType
import com.studyguardian.ai.ai.AiProviderRegistry
import com.studyguardian.ai.ai.GeminiAiService
import com.studyguardian.ai.security.PersonalAiKeyState
import com.studyguardian.ai.security.SecureAiKeyStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ApiKeyTestStatus {
    data object Idle : ApiKeyTestStatus
    data object Testing : ApiKeyTestStatus
    data class Success(val message: String, val modelName: String) : ApiKeyTestStatus
    data class Failure(val message: String, val errorType: AiProviderErrorType) : ApiKeyTestStatus
}

class AiSettingsViewModel(
    private val keyStore: SecureAiKeyStore,
    private val aiService: GeminiAiService
) : ViewModel() {

    val keyState: StateFlow<PersonalAiKeyState> = keyStore.state
    val providers: List<AiProvider> = AiProviderRegistry.listProviders()

    private val _testStatus = MutableStateFlow<ApiKeyTestStatus>(ApiKeyTestStatus.Idle)
    val testStatus: StateFlow<ApiKeyTestStatus> = _testStatus.asStateFlow()

    private var lastVerifiedKeyHash: Int? = null
    private var lastVerifiedModel: String? = null

    fun testConnection(rawKey: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isBlank()) {
            _testStatus.value = ApiKeyTestStatus.Failure(
                message = "Enter your Gemini API key before testing.",
                errorType = AiProviderErrorType.MISSING_KEY
            )
            return
        }

        viewModelScope.launch {
            _testStatus.value = ApiKeyTestStatus.Testing
            val res: AiConnectionTestResult = aiService.testPersonalApiKey(trimmed)
            if (res.isSuccess && res.selectedModel != null) {
                lastVerifiedKeyHash = trimmed.hashCode()
                lastVerifiedModel = res.selectedModel
                if (keyStore.hasApiKey(SecureAiKeyStore.PROVIDER_GEMINI)) {
                    keyStore.setDetectedModel(SecureAiKeyStore.PROVIDER_GEMINI, res.selectedModel)
                    keyStore.setQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI, false, res.message)
                }
                _testStatus.value = ApiKeyTestStatus.Success(res.message, res.selectedModel)
            } else {
                if (res.errorType == AiProviderErrorType.QUOTA_EXHAUSTED && keyStore.hasApiKey()) {
                    keyStore.setQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI, true, res.message)
                }
                _testStatus.value = ApiKeyTestStatus.Failure(res.message, res.errorType)
            }
        }
    }

    fun saveApiKey(rawKey: String, onSaved: (() -> Unit)? = null) {
        val trimmed = rawKey.trim()
        if (trimmed.isBlank()) {
            _testStatus.value = ApiKeyTestStatus.Failure(
                message = "API key cannot be empty.",
                errorType = AiProviderErrorType.MISSING_KEY
            )
            return
        }
        val detectedModel = if (lastVerifiedKeyHash == trimmed.hashCode()) lastVerifiedModel else null
        keyStore.saveApiKey(
            providerId = SecureAiKeyStore.PROVIDER_GEMINI,
            rawKey = trimmed,
            detectedModel = detectedModel
        )
        keyStore.setLastTestStatus(
            SecureAiKeyStore.PROVIDER_GEMINI,
            if (detectedModel != null) "Verified ($detectedModel)" else "Saved locally (untested)"
        )
        _testStatus.value = ApiKeyTestStatus.Success(
            message = "Personal Gemini API key encrypted & saved on this device.",
            modelName = detectedModel ?: "Auto-select on first query"
        )
        onSaved?.invoke()
    }

    fun removeApiKey() {
        keyStore.removeApiKey(SecureAiKeyStore.PROVIDER_GEMINI)
        lastVerifiedKeyHash = null
        lastVerifiedModel = null
        _testStatus.value = ApiKeyTestStatus.Idle
    }

    fun skipForNow() {
        keyStore.markSetupSkipped(true)
    }

    fun resetQuotaPause() {
        keyStore.setQuotaPaused(SecureAiKeyStore.PROVIDER_GEMINI, false, null)
        _testStatus.value = ApiKeyTestStatus.Idle
    }

    fun clearTestStatus() {
        _testStatus.value = ApiKeyTestStatus.Idle
    }
}
