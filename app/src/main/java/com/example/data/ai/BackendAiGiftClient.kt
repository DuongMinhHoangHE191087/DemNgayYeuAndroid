package com.example.data.ai

import com.example.data.remotesync.VercelRemoteSyncGateway
import com.example.shared.ai.AdviceSource
import com.example.shared.ai.AiGiftAdviceBundle
import com.example.shared.ai.AiGiftRequest
import com.example.shared.ai.LoveNoteDraft
import com.example.shared.ai.RelationshipTone
import com.example.shared.ai.RichGiftRecommendation
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

data class BackendGiftSuggestion(
    val title: String,
    val subtitle: String,
    val category: String,
    val estimatedCostVnd: Long,
    val reason: String,
)

data class BackendGiftQaResult(
    val answerText: String,
    val suggestions: List<BackendGiftSuggestion>,
    val followUpPrompts: List<String>,
    val remainingQuota: Int?,
    val dailyLimit: Int?,
)

data class GiftQaTurnPayload(
    val role: String,
    val text: String,
)

data class BackendGiftQaRequest(
    val language: String,
    val question: String,
    val occasion: String = "",
    val budgetMaxVnd: Long? = null,
    val loveDays: Int? = null,
    val interests: List<String> = emptyList(),
    val allergies: List<String> = emptyList(),
    val dislikes: List<String> = emptyList(),
    val history: List<GiftQaTurnPayload> = emptyList(),
)

sealed class BackendGiftAdviceOutcome {
    data class Success(val bundle: AiGiftAdviceBundle) : BackendGiftAdviceOutcome()
    data class ServerAiDisabled(val code: String, val message: String) : BackendGiftAdviceOutcome()
    data class GuardrailRejected(val code: String, val message: String) : BackendGiftAdviceOutcome()
    data class QuotaExceeded(val message: String) : BackendGiftAdviceOutcome()
    data class Unavailable(val reason: String) : BackendGiftAdviceOutcome()
}

sealed class BackendGiftQaOutcome {
    data class Success(val result: BackendGiftQaResult) : BackendGiftQaOutcome()
    data class ServerAiDisabled(val code: String, val message: String) : BackendGiftQaOutcome()
    data class GuardrailRejected(val code: String, val message: String) : BackendGiftQaOutcome()
    data class QuotaExceeded(val message: String) : BackendGiftQaOutcome()
    data class Unavailable(val reason: String) : BackendGiftQaOutcome()
}

/**
 * HTTP client calling `app-backend` hardened Gift AI endpoints (`/api/v1/ai/gift-advice` and
 * `/api/v1/ai/gift-qa`) using authenticated user Bearer token + device identity.
 */
class BackendAiGiftClient(
    private val baseUrlProvider: () -> String,
    private val accessTokenProvider: suspend () -> String?,
    private val deviceHashProvider: () -> String,
    private val appCheckTokenProvider: suspend () -> String? = { null },
    private val allowDebugHttp: Boolean = false,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val httpClient: OkHttpClient = defaultHttpClient(),
) {
    fun isConfigured(): Boolean = resolvedBaseUrl() != null

    suspend fun requestGiftAdvice(request: AiGiftRequest): BackendGiftAdviceOutcome = withContext(Dispatchers.IO) {
        val baseUrl = resolvedBaseUrl()
            ?: return@withContext BackendGiftAdviceOutcome.Unavailable("backend_not_configured")
        val token = runCatching { accessTokenProvider() }.getOrNull()?.trim().orEmpty()
        if (token.isEmpty()) {
            return@withContext BackendGiftAdviceOutcome.Unavailable("auth_required")
        }

        val bodyJson = buildAdvicePayload(request)
        when (val response = postJson("$baseUrl/api/v1/ai/gift-advice", token, bodyJson)) {
            is HttpCallResult.Success -> {
                val bundle = parseAdviceResponse(response.json, request, clock())
                    ?: return@withContext BackendGiftAdviceOutcome.Unavailable("invalid_response")
                BackendGiftAdviceOutcome.Success(bundle)
            }
            is HttpCallResult.HttpError -> {
                val code = response.code
                val msg = response.message
                when {
                    response.status == 503 && (code == "AI_DISABLED" || code == "AI_NOT_CONFIGURED") ->
                        BackendGiftAdviceOutcome.ServerAiDisabled(code, msg)
                    response.status == 429 || code == "AI_QUOTA_EXCEEDED" ->
                        BackendGiftAdviceOutcome.QuotaExceeded(msg)
                    (response.status == 400 && code == "PROMPT_INJECTION_BLOCKED") ||
                        (response.status == 422 && code == "OFF_TOPIC_REJECTED") ->
                        BackendGiftAdviceOutcome.GuardrailRejected(code, msg)
                    else -> BackendGiftAdviceOutcome.Unavailable("${response.status}:$code")
                }
            }
            is HttpCallResult.NetworkError -> BackendGiftAdviceOutcome.Unavailable(response.reason)
        }
    }

    suspend fun askGiftQuestion(request: BackendGiftQaRequest): BackendGiftQaOutcome = withContext(Dispatchers.IO) {
        val baseUrl = resolvedBaseUrl()
            ?: return@withContext BackendGiftQaOutcome.Unavailable("backend_not_configured")
        val token = runCatching { accessTokenProvider() }.getOrNull()?.trim().orEmpty()
        if (token.isEmpty()) {
            return@withContext BackendGiftQaOutcome.Unavailable("auth_required")
        }

        val bodyJson = buildQaPayload(request)
        when (val response = postJson("$baseUrl/api/v1/ai/gift-qa", token, bodyJson)) {
            is HttpCallResult.Success -> {
                val qa = parseQaResponse(response.json)
                    ?: return@withContext BackendGiftQaOutcome.Unavailable("invalid_response")
                BackendGiftQaOutcome.Success(qa)
            }
            is HttpCallResult.HttpError -> {
                val code = response.code
                val msg = response.message
                when {
                    response.status == 503 && (code == "AI_DISABLED" || code == "AI_NOT_CONFIGURED") ->
                        BackendGiftQaOutcome.ServerAiDisabled(code, msg)
                    response.status == 429 || code == "AI_QUOTA_EXCEEDED" ->
                        BackendGiftQaOutcome.QuotaExceeded(msg)
                    (response.status == 400 && code == "PROMPT_INJECTION_BLOCKED") ||
                        (response.status == 422 && code == "OFF_TOPIC_REJECTED") ->
                        BackendGiftQaOutcome.GuardrailRejected(code, msg)
                    else -> BackendGiftQaOutcome.Unavailable("${response.status}:$code")
                }
            }
            is HttpCallResult.NetworkError -> BackendGiftQaOutcome.Unavailable(response.reason)
        }
    }

    private fun resolvedBaseUrl(): String? {
        val raw = baseUrlProvider().trim()
        if (raw.isEmpty()) return null
        return runCatching {
            VercelRemoteSyncGateway.validateBackendBaseUrl(raw, allowDebugHttp)
        }.getOrNull()
    }

    private suspend fun postJson(
        url: String,
        accessToken: String,
        body: JSONObject,
    ): HttpCallResult {
        val reqBuilder = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .header("x-app-id", APP_ID)
            .header("Authorization", "Bearer $accessToken")
        val deviceHash = runCatching { deviceHashProvider().trim() }.getOrDefault("")
        if (deviceHash.isNotEmpty()) {
            reqBuilder.header("x-device-hash", deviceHash)
        }
        val appCheck = runCatching { appCheckTokenProvider()?.trim() }.getOrNull().orEmpty()
        if (appCheck.isNotEmpty()) {
            reqBuilder.header("X-Firebase-AppCheck", appCheck)
        }

        return try {
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(rawBody) }.getOrNull()
                if (resp.isSuccessful && json != null) {
                    HttpCallResult.Success(json)
                } else {
                    val errCode = json?.optString("code", "").orEmpty().ifBlank { "HTTP_${resp.code}" }
                    val errMsg = json?.optString("message", "").orEmpty()
                        .ifBlank { json?.optString("error", "").orEmpty() }
                        .ifBlank { "HTTP ${resp.code}" }
                    HttpCallResult.HttpError(resp.code, errCode, errMsg)
                }
            }
        } catch (err: Exception) {
            HttpCallResult.NetworkError(err.javaClass.simpleName)
        }
    }

    private fun buildAdvicePayload(request: AiGiftRequest): JSONObject {
        val dossier = request.dossier
        val region = if (dossier.occasionRegion.equals("INTL", ignoreCase = true)) "INTL" else "VN"
        return JSONObject().apply {
            put("language", if (request.isEnglish) "en" else "vi")
            put("occasion", request.occasionTitle.trim().take(120))
            put("occasionId", request.occasionId.trim().take(64))
            put("daysUntil", (request.daysUntilOccasion ?: 7).coerceIn(0, 3650))
            put("loveDays", request.loveDays.coerceIn(0, 50_000))
            put("budgetMaxVnd", dossier.budgetMaxVnd.coerceIn(0L, 1_000_000_000L))
            put("region", region)
            put("tone", request.tone.name)
            put("loveLanguages", boundedStringArray(dossier.loveLanguages.map { it.name }, 5, 40))
            put("interests", boundedStringArray(dossier.interestCategories.toList(), 14, 40))
            put("freeformLikes", dossier.freeformLikes.trim().take(260))
            put("allergies", boundedStringArray(dossier.foodAndCare.allergies, 15, 60))
            put("dislikes", boundedStringArray(dossier.foodAndCare.dislikesOrTaboos, 15, 60))
            put("favoriteColors", boundedStringArray(dossier.sizes.favoriteColors, 8, 30))
            put("favoriteScents", boundedStringArray(dossier.sizes.favoriteScents, 8, 40))
            put("favoriteFoods", boundedStringArray(dossier.foodAndCare.favoriteFoods, 10, 50))
            put("goToDrinks", dossier.foodAndCare.goToDrinks.trim().take(100))
            put("pastGifts", boundedStringArray(dossier.giftHistory.map { it.title }, 15, 80))
            put("extraNote", "")
        }
    }

    private fun buildQaPayload(request: BackendGiftQaRequest): JSONObject = JSONObject().apply {
        put("language", if (request.language == "en") "en" else "vi")
        put("question", request.question.trim().take(320))
        put("occasion", request.occasion.trim().take(100))
        request.budgetMaxVnd?.takeIf { it >= 0L }?.let { put("budgetMaxVnd", it.coerceAtMost(1_000_000_000L)) }
        request.loveDays?.takeIf { it >= 0 }?.let { put("loveDays", it.coerceAtMost(50_000)) }
        put("interests", boundedStringArray(request.interests, 10, 40))
        put("allergies", boundedStringArray(request.allergies, 10, 60))
        put("dislikes", boundedStringArray(request.dislikes, 10, 60))
        val historyArr = JSONArray()
        request.history.takeLast(4).forEach { turn ->
            val trimmed = turn.text.trim().take(240)
            if (trimmed.isNotEmpty() && (turn.role == "user" || turn.role == "model")) {
                historyArr.put(
                    JSONObject().apply {
                        put("role", turn.role)
                        put("text", trimmed)
                    },
                )
            }
        }
        put("history", historyArr)
    }

    private fun parseAdviceResponse(
        root: JSONObject,
        request: AiGiftRequest,
        nowMs: Long,
    ): AiGiftAdviceBundle? {
        val recsArray = root.optJSONArray("recommendations") ?: JSONArray()
        val recommendations = buildList {
            for (i in 0 until recsArray.length()) {
                val obj = recsArray.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim()
                val reason = obj.optString("reason", "").trim()
                if (title.isEmpty() || reason.isEmpty()) continue
                val steps = jsonStringList(obj.optJSONArray("preparationSteps"))
                val cost = obj.optLong("estimatedCostVnd", 0L).coerceAtLeast(0L)
                val priceLabel = obj.optString("priceLabel", "").trim()
                val leadDays = obj.optInt("preparationLeadDays", 1).coerceIn(0, 90)
                val interests = jsonStringList(obj.optJSONArray("matchedInterests"))
                add(
                    RichGiftRecommendation(
                        id = obj.optString("id", "").ifBlank { "srv_${i + 1}" },
                        title = title,
                        category = obj.optString("category", "").ifBlank { "GIFT" },
                        priceRangeLabel = priceLabel,
                        estimatedMinVnd = cost,
                        estimatedMaxVnd = cost,
                        matchScore = (96 - i * 4).coerceAtLeast(70),
                        reason = reason,
                        preparationPlan = steps.joinToString("\n") { "- $it" },
                        matchedInterests = interests,
                        leadTimeDays = leadDays,
                    ),
                )
            }
        }

        val notesArray = root.optJSONArray("loveNotes") ?: JSONArray()
        val loveNotes = buildList {
            for (i in 0 until notesArray.length()) {
                val obj = notesArray.optJSONObject(i) ?: continue
                val body = obj.optString("body", "").trim()
                val title = obj.optString("title", "").trim()
                if (body.isEmpty() || title.isEmpty()) continue
                val parsedTone = runCatching {
                    RelationshipTone.valueOf(obj.optString("tone", request.tone.name).uppercase())
                }.getOrDefault(request.tone)
                add(
                    LoveNoteDraft(
                        id = obj.optString("id", "").ifBlank { "srv_note_${i + 1}" },
                        tone = parsedTone,
                        title = title,
                        message = body,
                        occasionLabel = request.occasionTitle,
                    ),
                )
            }
        }

        if (recommendations.isEmpty() && loveNotes.isEmpty()) return null

        val quotaObj = root.optJSONObject("quota")
        val remaining = if (quotaObj != null && quotaObj.has("remaining")) {
            quotaObj.optInt("remaining")
        } else {
            null
        }
        val headline = if (request.isEnglish) {
            "Personalized gift plan for ${request.occasionTitle}"
        } else {
            "Gợi ý quà chuẩn gu cho dịp ${request.occasionTitle}"
        }

        return AiGiftAdviceBundle(
            source = AdviceSource.CLOUD_AI,
            occasionId = request.occasionId,
            occasionTitle = request.occasionTitle,
            summaryHeadline = headline,
            recommendations = recommendations,
            loveNotes = loveNotes,
            tabooWarnings = jsonStringList(root.optJSONArray("tabooWarnings")),
            prepTimeline = jsonStringList(root.optJSONArray("prepTimeline")),
            usedFreeAllowance = true,
            remainingFreeAllowance = remaining,
            generatedAtEpochMs = nowMs,
        )
    }

    private fun parseQaResponse(root: JSONObject): BackendGiftQaResult? {
        val answerText = root.optString("answerText", "").trim()
        if (answerText.isEmpty()) return null
        val sugArray = root.optJSONArray("suggestions") ?: JSONArray()
        val suggestions = buildList {
            for (i in 0 until sugArray.length()) {
                val obj = sugArray.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim()
                if (title.isEmpty()) continue
                add(
                    BackendGiftSuggestion(
                        title = title,
                        subtitle = obj.optString("subtitle", "").trim(),
                        category = obj.optString("category", "GIFT_COMBO"),
                        estimatedCostVnd = obj.optLong("estimatedCostVnd", 300_000L).coerceAtLeast(0L),
                        reason = obj.optString("reason", "").trim(),
                    ),
                )
            }
        }
        val quotaObj = root.optJSONObject("quota")
        return BackendGiftQaResult(
            answerText = answerText,
            suggestions = suggestions,
            followUpPrompts = jsonStringList(root.optJSONArray("followUpPrompts")),
            remainingQuota = quotaObj?.takeIf { it.has("remaining") }?.optInt("remaining"),
            dailyLimit = quotaObj?.takeIf { it.has("limit") }?.optInt("limit"),
        )
    }

    private fun boundedStringArray(items: List<String>, maxItems: Int, maxLen: Int): JSONArray = JSONArray().apply {
        items.asSequence()
            .map { it.trim().take(maxLen) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(maxItems)
            .forEach { put(it) }
    }

    private fun jsonStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i, "").trim()
                if (item.isNotEmpty()) add(item)
            }
        }
    }

    private sealed class HttpCallResult {
        data class Success(val json: JSONObject) : HttpCallResult()
        data class HttpError(val status: Int, val code: String, val message: String) : HttpCallResult()
        data class NetworkError(val reason: String) : HttpCallResult()
    }

    companion object {
        private const val APP_ID = "inlove"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(22, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .build()
    }
}
