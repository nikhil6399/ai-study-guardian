package com.studyguardian.ai.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Official Google Gemini Developer API client using each student's personal API key.
 *
 * Security & Free-Tier rules:
 * - Passes key ONLY via `x-goog-api-key` HTTP header (never in URLs or logs).
 * - Never logs the API key or installs verbose HTTP body/header interceptors.
 * - Dynamically checks `/v1beta/models` for currently supported Flash models rather than
 *   hardcoding or assuming any single model will remain available forever.
 */
class GeminiByokProvider : AiProvider {

    override val id: String = PROVIDER_ID
    override val displayName: String = "Google Gemini AI"
    override val getApiKeyUrl: String = "https://aistudio.google.com/apikey"
    override val pricingDocsUrl: String = "https://ai.google.dev/gemini-api/docs/pricing"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    override suspend fun testConnection(apiKey: String): AiConnectionTestResult = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isBlank()) {
            return@withContext AiConnectionTestResult(
                isSuccess = false,
                errorType = AiProviderErrorType.MISSING_KEY,
                message = "Please enter your Gemini API key first."
            )
        }

        try {
            val modelsResult = fetchSupportedModels(trimmedKey)
            if (modelsResult.isFailure) {
                val err = modelsResult.exceptionOrNull()
                val mapped = mapHttpOrException(err)
                return@withContext AiConnectionTestResult(
                    isSuccess = false,
                    errorType = mapped.first,
                    message = mapped.second
                )
            }

            val models = modelsResult.getOrThrow()
            if (models.isEmpty()) {
                return@withContext AiConnectionTestResult(
                    isSuccess = false,
                    errorType = AiProviderErrorType.MODEL_UNAVAILABLE,
                    message = "Your Gemini API key connected, but no generateContent-capable models are currently available."
                )
            }

            val selectedModel = selectBestFreeTierModel(models)
            // Verify actual generateContent call works (catches exhausted quota or key restrictions)
            val probeBody = JSONObject().apply {
                put("contents", JSONArray().put(
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", "Reply with OK.")))
                ))
                put("generationConfig", JSONObject().apply {
                    put("maxOutputTokens", 12)
                    put("temperature", 0.0)
                })
            }
            val probeReq = Request.Builder()
                .url("$BASE_URL/models/$selectedModel:generateContent")
                .header(HEADER_API_KEY, trimmedKey)
                .post(probeBody.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            client.newCall(probeReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val bodyStr = resp.body?.string().orEmpty()
                    val mapped = mapHttpCode(resp.code, bodyStr)
                    return@withContext AiConnectionTestResult(
                        isSuccess = false,
                        availableModels = models,
                        errorType = mapped.first,
                        message = mapped.second
                    )
                }
            }

            AiConnectionTestResult(
                isSuccess = true,
                selectedModel = selectedModel,
                availableModels = models,
                errorType = AiProviderErrorType.NONE,
                message = "Connected successfully! Active model: $selectedModel (${models.size} models available)."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val mapped = mapHttpOrException(e)
            AiConnectionTestResult(
                isSuccess = false,
                errorType = mapped.first,
                message = mapped.second
            )
        }
    }

    override suspend fun generateJson(
        apiKey: String,
        prompt: String,
        preferredModel: String?,
        responseSchemaJson: JSONObject?,
        timeoutMs: Long
    ): AiJsonGenerationResult = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isBlank()) {
            return@withContext AiJsonGenerationResult(
                isSuccess = false,
                errorType = AiProviderErrorType.MISSING_KEY,
                errorMessage = "Personal Gemini API key is not configured."
            )
        }

        val modelToUse = resolveModelForCall(trimmedKey, preferredModel)
            ?: return@withContext AiJsonGenerationResult(
                isSuccess = false,
                errorType = AiProviderErrorType.NETWORK_ERROR,
                errorMessage = "Unable to discover an available Gemini model. Check your internet connection or API key."
            )

        val requestPayload = JSONObject().apply {
            put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            ))
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
                if (responseSchemaJson != null) {
                    put("responseSchema", responseSchemaJson)
                }
            })
        }

        executeGenerateJson(trimmedKey, modelToUse, requestPayload, allowModelFallback = true)
    }

    private fun executeGenerateJson(
        apiKey: String,
        modelName: String,
        payload: JSONObject,
        allowModelFallback: Boolean
    ): AiJsonGenerationResult {
        val req = Request.Builder()
            .url("$BASE_URL/models/$modelName:generateContent")
            .header(HEADER_API_KEY, apiKey)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        return try {
            client.newCall(req).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    if (resp.code == 404 && allowModelFallback) {
                        val discovered = fetchSupportedModels(apiKey).getOrNull().orEmpty()
                        val alt = selectBestFreeTierModel(discovered.filterNot { it == modelName })
                        if (alt != null && alt != modelName) {
                            return executeGenerateJson(apiKey, alt, payload, allowModelFallback = false)
                        }
                    }
                    val mapped = mapHttpCode(resp.code, rawBody)
                    return AiJsonGenerationResult(
                        isSuccess = false,
                        errorType = mapped.first,
                        errorMessage = mapped.second
                    )
                }

                val text = extractCandidateText(rawBody)
                if (text.isNullOrBlank()) {
                    AiJsonGenerationResult(
                        isSuccess = false,
                        errorType = AiProviderErrorType.UNKNOWN,
                        errorMessage = "Gemini returned an empty JSON payload."
                    )
                } else {
                    AiJsonGenerationResult(
                        isSuccess = true,
                        jsonText = text,
                        modelUsed = modelName
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val mapped = mapHttpOrException(e)
            AiJsonGenerationResult(
                isSuccess = false,
                errorType = mapped.first,
                errorMessage = mapped.second
            )
        }
    }

    override fun streamText(
        apiKey: String,
        prompt: String,
        preferredModel: String?
    ): Flow<AiProviderStreamEvent> = flow {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isBlank()) {
            emit(AiProviderStreamEvent.Failed(AiProviderErrorType.MISSING_KEY, "Personal Gemini API key is not configured."))
            return@flow
        }

        val initialModel = resolveModelForCall(trimmedKey, preferredModel)
        if (initialModel == null) {
            emit(
                AiProviderStreamEvent.Failed(
                    AiProviderErrorType.NETWORK_ERROR,
                    "Unable to reach Gemini models list. Check internet or your API key."
                )
            )
            return@flow
        }

        val payload = JSONObject().apply {
            put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            ))
        }

        var currentModel: String = initialModel
        var attempt = 0
        var succeeded = false
        while (attempt < 2 && !succeeded) {
            attempt++
            val req = Request.Builder()
                .url("$BASE_URL/models/$currentModel:streamGenerateContent?alt=sse")
                .header(HEADER_API_KEY, trimmedKey)
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            try {
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val errBody = resp.body?.string().orEmpty()
                        if (resp.code == 404 && attempt == 1) {
                            val discovered = fetchSupportedModels(trimmedKey).getOrNull().orEmpty()
                            val alt = selectBestFreeTierModel(discovered.filterNot { it == currentModel })
                            if (alt != null && alt != currentModel) {
                                currentModel = alt
                                return@use
                            }
                        }
                        val mapped = mapHttpCode(resp.code, errBody)
                        emit(AiProviderStreamEvent.Failed(mapped.first, mapped.second))
                        return@flow
                    }

                    val source = resp.body?.source()
                    if (source == null) {
                        emit(AiProviderStreamEvent.Failed(AiProviderErrorType.UNKNOWN, "Empty response stream from Gemini."))
                        return@flow
                    }

                    val dataBuffer = StringBuilder()
                    while (!source.exhausted()) {
                        val line = source.readUtf8Line() ?: break
                        if (line.startsWith("data:")) {
                            val jsonPart = line.removePrefix("data:").trim()
                            if (jsonPart.isNotEmpty() && jsonPart != "[DONE]") {
                                dataBuffer.append(jsonPart)
                            }
                        } else if (line.isBlank() && dataBuffer.isNotEmpty()) {
                            val chunkText = extractCandidateText(dataBuffer.toString())
                            dataBuffer.clear()
                            if (!chunkText.isNullOrEmpty()) {
                                emit(AiProviderStreamEvent.Delta(chunkText))
                            }
                        }
                    }
                    if (dataBuffer.isNotEmpty()) {
                        val chunkText = extractCandidateText(dataBuffer.toString())
                        if (!chunkText.isNullOrEmpty()) {
                            emit(AiProviderStreamEvent.Delta(chunkText))
                        }
                    }

                    succeeded = true
                    emit(AiProviderStreamEvent.Completed(currentModel))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val mapped = mapHttpOrException(e)
                emit(AiProviderStreamEvent.Failed(mapped.first, mapped.second))
                return@flow
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun resolveModelForCall(apiKey: String, preferredModel: String?): String? {
        if (!preferredModel.isNullOrBlank() && DEPRECATED_MODEL_PREFIXES.none { preferredModel.startsWith(it) }) {
            return preferredModel
        }
        val discovered = fetchSupportedModels(apiKey).getOrNull().orEmpty()
        return selectBestFreeTierModel(discovered) ?: PREFERRED_MODEL_ORDER.first()
    }

    private fun fetchSupportedModels(apiKey: String): Result<List<String>> {
        val req = Request.Builder()
            .url("$BASE_URL/models?pageSize=50")
            .header(HEADER_API_KEY, apiKey)
            .get()
            .build()

        return try {
            client.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return Result.failure(GeminiHttpException(resp.code, bodyStr))
                }
                val root = JSONObject(bodyStr)
                val modelsArr = root.optJSONArray("models") ?: JSONArray()
                val supported = mutableListOf<String>()
                for (i in 0 until modelsArr.length()) {
                    val m = modelsArr.optJSONObject(i) ?: continue
                    val fullName = m.optString("name", "")
                    val methods = m.optJSONArray("supportedGenerationMethods")
                    var supportsGenerate = false
                    if (methods != null) {
                        for (j in 0 until methods.length()) {
                            if (methods.optString(j) == "generateContent") {
                                supportsGenerate = true
                                break
                            }
                        }
                    }
                    if (supportsGenerate && fullName.startsWith("models/gemini")) {
                        supported.add(fullName.removePrefix("models/"))
                    }
                }
                Result.success(supported)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun selectBestFreeTierModel(models: List<String>): String? {
        if (models.isEmpty()) return null
        for (preferred in PREFERRED_MODEL_ORDER) {
            val match = models.firstOrNull { it == preferred || it.startsWith("$preferred-") }
            if (match != null) return match
        }
        return models.firstOrNull { it.contains("flash", ignoreCase = true) && !it.contains("image", ignoreCase = true) }
            ?: models.firstOrNull { !it.contains("pro", ignoreCase = true) }
            ?: models.first()
    }

    private fun extractCandidateText(rawJson: String): String? {
        return runCatching {
            val root = JSONObject(rawJson)
            val candidates = root.optJSONArray("candidates") ?: return null
            if (candidates.length() == 0) return null
            val content = candidates.optJSONObject(0)?.optJSONObject("content") ?: return null
            val parts = content.optJSONArray("parts") ?: return null
            buildString {
                for (i in 0 until parts.length()) {
                    append(parts.optJSONObject(i)?.optString("text", "").orEmpty())
                }
            }
        }.getOrNull()
    }

    private fun mapHttpOrException(e: Throwable?): Pair<AiProviderErrorType, String> {
        return when (e) {
            is GeminiHttpException -> mapHttpCode(e.code, e.rawBody)
            is IOException -> AiProviderErrorType.NETWORK_ERROR to "Network error while contacting Google Gemini AI. Check your connection."
            else -> AiProviderErrorType.UNKNOWN to "Unable to contact Gemini AI right now."
        }
    }

    private fun mapHttpCode(code: Int, rawBody: String): Pair<AiProviderErrorType, String> {
        val apiMessage = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")

        return when (code) {
            400, 401, 403 -> {
                if (apiMessage.contains("API key", ignoreCase = true) || code == 401 || code == 403) {
                    AiProviderErrorType.INVALID_KEY to "Invalid or unauthorized Gemini API key. Please check your key in AI Settings."
                } else {
                    AiProviderErrorType.INVALID_KEY to (apiMessage.ifBlank { "Invalid request or API key." })
                }
            }
            404 -> AiProviderErrorType.MODEL_UNAVAILABLE to "Selected Gemini model is unavailable for this API key."
            429 -> {
                val isQuota = apiMessage.contains("quota", ignoreCase = true) || apiMessage.contains("exhausted", ignoreCase = true)
                if (isQuota) {
                    AiProviderErrorType.QUOTA_EXHAUSTED to "Your personal Gemini free-tier quota is exhausted. Online AI is paused; offline study tools continue working."
                } else {
                    AiProviderErrorType.RATE_LIMITED to "Gemini rate limit reached. Please wait a moment and try again."
                }
            }
            else -> AiProviderErrorType.UNKNOWN to (apiMessage.ifBlank { "Gemini service returned HTTP $code." })
        }
    }

    private class GeminiHttpException(val code: Int, val rawBody: String) : Exception("HTTP $code")

    companion object {
        const val PROVIDER_ID = "gemini"
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        private const val HEADER_API_KEY = "x-goog-api-key"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private val PREFERRED_MODEL_ORDER = listOf(
            "gemini-3.8-flash",
            "gemini-3.5-flash-lite"
        )

        private val DEPRECATED_MODEL_PREFIXES = listOf(
            "gemini-1.5",
            "gemini-pro",
            "gemini-2.0",
            "gemini-2.5"
        )
    }
}
