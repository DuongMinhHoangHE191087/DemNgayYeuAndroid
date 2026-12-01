package com.example.data.ai

import com.example.shared.ai.AiGiftAdviceBundle
import com.example.shared.ai.AiGiftRequest
import com.example.shared.ai.ByokErrorCode
import com.example.shared.ai.ByokTestResult
import com.example.shared.ai.DirectGeminiGateway
import com.example.shared.ai.GeminiModelCatalog
import com.example.shared.ai.GeminiQaRequest
import com.example.shared.ai.GeminiQaResponse
import com.example.shared.ai.GeminiRestWireCodec
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Direct client calling Google Gemini REST API using the user's BYOK API key.
 *
 * Strict Privacy & Security Invariants:
 * - Direct connection to `https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent`.
 * - API Key is passed EXCLUSIVELY via header `x-goog-api-key: <key>`.
 * - STRICTLY FORBIDDEN in URL query parameters (`?key=`).
 * - Dedicated [OkHttpClient] with NO HTTP logging interceptor (prevents sensitive key leakage in logs).
 * - Redirects disabled (`followRedirects = false`, `followSslRedirects = false`).
 */
class DirectGeminiApiClient(
    private val httpClient: OkHttpClient = createDefaultClient(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = { System.currentTimeMillis() },
) : DirectGeminiGateway {

    override suspend fun testConnection(apiKey: String, modelId: String): ByokTestResult = withContext(ioDispatcher) {
        val trimmedKey = apiKey.trim()
        val sanitizedModel = GeminiModelCatalog.sanitizeModelId(modelId)

        if (trimmedKey.isEmpty()) {
            return@withContext ByokTestResult(
                success = false,
                modelId = sanitizedModel,
                latencyMs = 0L,
                errorCode = ByokErrorCode.EMPTY_KEY,
                messageVi = "Chưa nhập API key.",
                messageEn = "API key cannot be blank.",
            )
        }

        val startMs = clock()
        val endpointUrl = GeminiRestWireCodec.buildEndpointUrl(sanitizedModel)
        assertKeyNotInUrl(endpointUrl)

        val requestBody = GeminiRestWireCodec.buildTestConnectionRequestBody()
            .toRequestBody(JSON_MEDIA_TYPE)

        val request = Request.Builder()
            .url(endpointUrl)
            .header(HEADER_API_KEY, trimmedKey)
            .post(requestBody)
            .build()

        try {
            httpClient.newCall(request).execute().use { response ->
                val latency = clock() - startMs
                if (response.isSuccessful) {
                    val rawBody = response.body?.string().orEmpty()
                    val candidate = GeminiRestWireCodec.extractCandidateText(rawBody)
                    if (candidate != null) {
                        ByokTestResult(
                            success = true,
                            modelId = sanitizedModel,
                            latencyMs = latency,
                            messageVi = "Kết nối thành công! Gemini phản hồi tốt ($latency ms).",
                            messageEn = "Connected successfully! Gemini responded in $latency ms.",
                        )
                    } else {
                        ByokTestResult(
                            success = false,
                            modelId = sanitizedModel,
                            latencyMs = latency,
                            errorCode = ByokErrorCode.PARSE_ERROR,
                            messageVi = "Phản hồi từ Gemini không đúng định dạng.",
                            messageEn = "Unexpected response format from Gemini.",
                        )
                    }
                } else {
                    val errorResult = GeminiRestWireCodec.mapHttpError(response.code, isEnglish = false)
                    errorResult.copy(latencyMs = latency, modelId = sanitizedModel)
                }
            }
        } catch (e: Exception) {
            val latency = clock() - startMs
            ByokTestResult(
                success = false,
                modelId = sanitizedModel,
                latencyMs = latency,
                errorCode = ByokErrorCode.NETWORK_ERROR,
                messageVi = "Không thể kết nối đến máy chủ Google Gemini: ${e.message}",
                messageEn = "Network connection to Google Gemini failed: ${e.message}",
            )
        }
    }

    override suspend fun generateGiftAdvice(
        apiKey: String,
        modelId: String,
        request: AiGiftRequest,
    ): AiGiftAdviceBundle = withContext(ioDispatcher) {
        val trimmedKey = apiKey.trim()
        require(trimmedKey.isNotEmpty()) { "BYOK API key cannot be blank" }

        val sanitizedModel = GeminiModelCatalog.sanitizeModelId(modelId)
        val endpointUrl = GeminiRestWireCodec.buildEndpointUrl(sanitizedModel)
        assertKeyNotInUrl(endpointUrl)

        val requestJson = GeminiRestWireCodec.buildGiftAdviceRequestBody(request)
        val requestBody = requestJson.toRequestBody(JSON_MEDIA_TYPE)

        val httpRequest = Request.Builder()
            .url(endpointUrl)
            .header(HEADER_API_KEY, trimmedKey)
            .post(requestBody)
            .build()

        val rawResponse = executeCall(httpRequest)
        val parsed = GeminiRestWireCodec.parseGiftAdviceResponse(
            rawResponseJson = rawResponse,
            request = request,
            nowEpochMs = clock(),
        ) ?: throw IOException("Failed to parse Gemini gift advice JSON response")

        parsed
    }

    override suspend fun askLoveAssistant(
        apiKey: String,
        modelId: String,
        request: GeminiQaRequest,
    ): GeminiQaResponse = withContext(ioDispatcher) {
        val trimmedKey = apiKey.trim()
        require(trimmedKey.isNotEmpty()) { "BYOK API key cannot be blank" }

        val sanitizedModel = GeminiModelCatalog.sanitizeModelId(modelId)
        val endpointUrl = GeminiRestWireCodec.buildEndpointUrl(sanitizedModel)
        assertKeyNotInUrl(endpointUrl)

        val requestJson = GeminiRestWireCodec.buildInteractiveQaRequestBody(request)
        val requestBody = requestJson.toRequestBody(JSON_MEDIA_TYPE)

        val httpRequest = Request.Builder()
            .url(endpointUrl)
            .header(HEADER_API_KEY, trimmedKey)
            .post(requestBody)
            .build()

        val rawResponse = executeCall(httpRequest)
        val parsed = GeminiRestWireCodec.parseInteractiveQaResponse(
            rawResponseJson = rawResponse,
            modelId = sanitizedModel,
            nowEpochMs = clock(),
        ) ?: throw IOException("Failed to parse Gemini interactive QA JSON response")

        parsed
    }

    private fun executeCall(request: Request): String {
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errorBody = response.body?.string().orEmpty()
                throw IOException("Gemini API error (HTTP ${response.code}): $errorBody")
            }
            return response.body?.string() ?: throw IOException("Empty response from Gemini API")
        }
    }

    private fun assertKeyNotInUrl(url: String) {
        check(!url.contains("key=") && !url.contains("apiKey=")) {
            "Security violation: API Key must NEVER be placed in the URL query string."
        }
    }

    companion object {
        const val HEADER_API_KEY = "x-goog-api-key"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun createDefaultClient(): OkHttpClient =
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(35, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .followRedirects(false)
                .followSslRedirects(false)
                .build()
    }
}
