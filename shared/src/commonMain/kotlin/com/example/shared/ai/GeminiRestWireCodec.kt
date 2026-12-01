package com.example.shared.ai

import com.example.shared.catalog.BudgetTier
import com.example.shared.catalog.CoupleItemEntry
import com.example.shared.catalog.DiningSpotIdea
import com.example.shared.catalog.GiftComboItem
import com.example.shared.catalog.ItemSourceOrigin
import com.example.shared.catalog.LocalizedText
import com.example.shared.catalog.MilestoneGuideItem
import com.example.shared.catalog.OutingTrendIdea
import com.example.shared.catalog.RecipientTarget
import com.example.shared.catalog.SubtletyLevel
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class GeminiPart(
    val text: String? = null,
)

@Serializable
data class GeminiContent(
    val role: String? = null,
    val parts: List<GeminiPart> = emptyList(),
)

@Serializable
data class GeminiGenerationConfig(
    val temperature: Double? = null,
    val topP: Double? = null,
    val topK: Int? = null,
    val maxOutputTokens: Int? = null,
    val responseMimeType: String? = null,
)

@Serializable
data class GeminiGenerateRequest(
    val contents: List<GeminiContent>,
    val systemInstruction: GeminiContent? = null,
    val generationConfig: GeminiGenerationConfig? = null,
)

@Serializable
data class GeminiCandidate(
    val content: GeminiContent? = null,
    val finishReason: String? = null,
    val index: Int? = null,
)

@Serializable
data class GeminiUsageMetadata(
    val promptTokenCount: Int? = null,
    val candidatesTokenCount: Int? = null,
    val totalTokenCount: Int? = null,
)

@Serializable
data class GeminiGenerateResponse(
    val candidates: List<GeminiCandidate> = emptyList(),
    val usageMetadata: GeminiUsageMetadata? = null,
)

@Serializable
data class GeminiModelInfo(
    val name: String,
    val version: String? = null,
    val displayName: String? = null,
    val description: String? = null,
    val supportedGenerationMethods: List<String> = emptyList(),
)

@Serializable
data class GeminiModelListResponse(
    val models: List<GeminiModelInfo> = emptyList(),
)

@Serializable
data class GeminiRawGiftAdviceResponse(
    val summaryHeadline: String = "",
    val recommendations: List<RichGiftRecommendation> = emptyList(),
    val loveNotes: List<LoveNoteDraft> = emptyList(),
    val tabooWarnings: List<String> = emptyList(),
    val prepTimeline: List<String> = emptyList(),
)

@Serializable
data class RawGeminiSuggestion(
    val type: String = "GIFT_COMBO",
    val titleVi: String = "",
    val titleEn: String = "",
    val subtitleVi: String = "",
    val subtitleEn: String = "",
    val descriptionVi: String = "",
    val descriptionEn: String = "",
    val budgetTier: String = "MID_300K_800K",
    val minVnd: Long = 0L,
    val maxVnd: Long = 0L,
    val minUsd: Int = 0,
    val maxUsd: Int = 0,
    val recipient: String = "ANY",
    val subtlety: String = "SUBTLE_EVERYDAY",
    val cuisineCategoryVi: String = "",
    val cuisineCategoryEn: String = "",
    val signatureDishes: List<String> = emptyList(),
    val stepByStepPlan: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val markets: List<String> = listOf("VN", "GLOBAL"),
)

@Serializable
data class GeminiRawQaResponse(
    val answerMarkdown: String = "",
    val followUpPrompts: List<String> = emptyList(),
    val suggestions: List<RawGeminiSuggestion> = emptyList(),
)

object GeminiRestWireCodec {

    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
    }

    fun buildEndpointUrl(modelId: String): String {
        val sanitized = GeminiModelCatalog.sanitizeModelId(modelId)
        return "https://generativelanguage.googleapis.com/v1beta/models/$sanitized:generateContent"
    }

    fun buildTestConnectionRequestBody(): String {
        val request = GeminiGenerateRequest(
            contents = listOf(
                GeminiContent(
                    role = "user",
                    parts = listOf(GeminiPart(text = "Hello, please reply with 'pong'.")),
                ),
            ),
            generationConfig = GeminiGenerationConfig(
                maxOutputTokens = 16,
                temperature = 0.1,
            ),
        )
        return json.encodeToString(GeminiGenerateRequest.serializer(), request)
    }

    fun buildGiftAdviceRequestBody(request: AiGiftRequest): String {
        val payload = AiPromptBuilder.build(request)
        val fullPrompt = buildString {
            appendLine(payload.userPrompt)
            appendLine()
            appendLine("Strict JSON output requirement:")
            appendLine("Return a single JSON object matching this schema:")
            appendLine(payload.responseJsonSchema)
        }

        val geminiReq = GeminiGenerateRequest(
            systemInstruction = GeminiContent(
                parts = listOf(GeminiPart(text = payload.systemInstruction)),
            ),
            contents = listOf(
                GeminiContent(
                    role = "user",
                    parts = listOf(GeminiPart(text = fullPrompt)),
                ),
            ),
            generationConfig = GeminiGenerationConfig(
                temperature = 0.7,
                maxOutputTokens = 2048,
                responseMimeType = "application/json",
            ),
        )
        return json.encodeToString(GeminiGenerateRequest.serializer(), geminiReq)
    }

    fun buildInteractiveQaRequestBody(request: GeminiQaRequest): String {
        val systemPrompt = ByokGeminiPromptBuilder.buildSystemPrompt(request)
        val contents = mutableListOf<GeminiContent>()

        for (turn in request.history.takeLast(6)) {
            contents.add(
                GeminiContent(
                    role = if (turn.role == "model") "model" else "user",
                    parts = listOf(GeminiPart(text = turn.text)),
                ),
            )
        }

        val jsonInstruction = """
Respond with a JSON object conforming strictly to this format:
{
  "answerMarkdown": "Your detailed, warm, and structured romantic advice in markdown",
  "followUpPrompts": ["Short question 1?", "Short question 2?"],
  "suggestions": [
    {
      "type": "GIFT_COMBO" | "COUPLE_ITEM" | "DINING_SPOT" | "OUTING_TREND" | "MILESTONE_OCCASION",
      "titleVi": "Tiêu đề tiếng Việt",
      "titleEn": "English Title",
      "subtitleVi": "Mô tả ngắn tiếng Việt",
      "subtitleEn": "Short English description",
      "budgetTier": "UNDER_300K" | "MID_300K_800K" | "PREMIUM_800K_2M" | "LUXURY_2M_PLUS",
      "recipient": "FOR_HER" | "FOR_HIM" | "FOR_BOTH" | "ANY",
      "tags": ["tag1", "tag2"]
    }
  ]
}
""".trimIndent()

        val userMessage = "${request.question}\n\n$jsonInstruction"
        contents.add(
            GeminiContent(
                role = "user",
                parts = listOf(GeminiPart(text = userMessage)),
            ),
        )

        val geminiReq = GeminiGenerateRequest(
            systemInstruction = GeminiContent(
                parts = listOf(GeminiPart(text = systemPrompt)),
            ),
            contents = contents,
            generationConfig = GeminiGenerationConfig(
                temperature = 0.75,
                maxOutputTokens = 2048,
                responseMimeType = "application/json",
            ),
        )
        return json.encodeToString(GeminiGenerateRequest.serializer(), geminiReq)
    }

    fun extractCandidateText(rawResponseJson: String): String? {
        if (rawResponseJson.isBlank()) return null
        val response = runCatching {
            json.decodeFromString(GeminiGenerateResponse.serializer(), rawResponseJson)
        }.getOrNull() ?: return null

        val text = response.candidates.firstOrNull()?.content?.parts
            ?.mapNotNull { it.text }
            ?.joinToString("")
            ?.trim()
            ?: return null

        return stripMarkdownFences(text)
    }

    fun stripMarkdownFences(raw: String): String {
        var text = raw.trim()
        if (text.startsWith("```json", ignoreCase = true)) {
            text = text.substring(7)
        } else if (text.startsWith("```")) {
            text = text.substring(3)
        }
        if (text.endsWith("```")) {
            text = text.substring(0, text.length - 3)
        }
        return text.trim()
    }

    fun parseGiftAdviceResponse(
        rawResponseJson: String,
        request: AiGiftRequest,
        nowEpochMs: Long,
    ): AiGiftAdviceBundle? {
        val candidateText = extractCandidateText(rawResponseJson) ?: return null
        val parsed = runCatching {
            json.decodeFromString(GeminiRawGiftAdviceResponse.serializer(), candidateText)
        }.getOrNull() ?: return null

        return AiGiftAdviceBundle(
            source = AdviceSource.BYOK_DIRECT_GEMINI,
            occasionId = request.occasionId,
            occasionTitle = request.occasionTitle,
            summaryHeadline = parsed.summaryHeadline.ifBlank { "Gợi ý quà tặng từ cá nhân hóa Gemini BYOK" },
            recommendations = parsed.recommendations,
            loveNotes = parsed.loveNotes,
            tabooWarnings = parsed.tabooWarnings,
            prepTimeline = parsed.prepTimeline,
            usedFreeAllowance = false,
            remainingFreeAllowance = null,
            generatedAtEpochMs = nowEpochMs,
        )
    }

    fun parseInteractiveQaResponse(
        rawResponseJson: String,
        modelId: String,
        nowEpochMs: Long,
    ): GeminiQaResponse? {
        val candidateText = extractCandidateText(rawResponseJson) ?: return null
        val parsed = runCatching {
            json.decodeFromString(GeminiRawQaResponse.serializer(), candidateText)
        }.getOrNull() ?: return null

        val suggestions = parsed.suggestions.mapIndexed { idx, raw ->
            val suggestionId = "ai_${nowEpochMs}_${idx + 1}"
            val typeUpper = raw.type.trim().uppercase()

            val title = LocalizedText(
                vi = raw.titleVi.ifBlank { raw.titleEn },
                en = raw.titleEn.ifBlank { raw.titleVi },
            )
            val subtitle = LocalizedText(
                vi = raw.subtitleVi.ifBlank { raw.descriptionVi },
                en = raw.subtitleEn.ifBlank { raw.descriptionEn },
            )
            val budgetTier = runCatching { BudgetTier.valueOf(raw.budgetTier) }.getOrDefault(BudgetTier.MID_300K_800K)
            val recipient = runCatching { RecipientTarget.valueOf(raw.recipient) }.getOrDefault(RecipientTarget.ANY)
            val subtlety = runCatching { SubtletyLevel.valueOf(raw.subtlety) }.getOrDefault(SubtletyLevel.SUBTLE_EVERYDAY)

            when {
                typeUpper.contains("COUPLE") -> GeminiSuggestedCatalogItem(
                    suggestionId = suggestionId,
                    kind = GeminiSuggestionKind.COUPLE_ITEM,
                    coupleItem = CoupleItemEntry(
                        id = suggestionId,
                        title = title,
                        subtitle = subtitle,
                        subtlety = subtlety,
                        budgetTier = budgetTier,
                        minVnd = raw.minVnd,
                        maxVnd = raw.maxVnd,
                        interestTags = raw.tags,
                        markets = raw.markets,
                        origin = ItemSourceOrigin.USER_AI_SAVED,
                    ),
                )
                typeUpper.contains("DINING") || typeUpper.contains("FOOD") || typeUpper.contains("RESTAURANT") -> GeminiSuggestedCatalogItem(
                    suggestionId = suggestionId,
                    kind = GeminiSuggestionKind.DINING_SPOT,
                    diningSpot = DiningSpotIdea(
                        id = suggestionId,
                        title = title,
                        cuisineCategory = LocalizedText(vi = raw.cuisineCategoryVi.ifBlank { "Ẩm thực lãng mạn" }, en = raw.cuisineCategoryEn.ifBlank { "Romantic Dining" }),
                        signatureDishes = raw.signatureDishes.map { LocalizedText(vi = it, en = it) },
                        ambience = subtitle,
                        budgetTier = budgetTier,
                        minVnd = raw.minVnd,
                        maxVnd = raw.maxVnd,
                        interestTags = raw.tags,
                        markets = raw.markets,
                        origin = ItemSourceOrigin.USER_AI_SAVED,
                    ),
                )
                typeUpper.contains("OUTING") || typeUpper.contains("DATE") || typeUpper.contains("TREND") -> GeminiSuggestedCatalogItem(
                    suggestionId = suggestionId,
                    kind = GeminiSuggestionKind.OUTING_TREND,
                    outingTrend = OutingTrendIdea(
                        id = suggestionId,
                        title = title,
                        trendSource = "Gemini Romantic Assistant",
                        vibeSummary = subtitle,
                        stepByStepPlan = raw.stepByStepPlan.map { LocalizedText(vi = it, en = it) },
                        budgetTier = budgetTier,
                        minVnd = raw.minVnd,
                        maxVnd = raw.maxVnd,
                        interestTags = raw.tags,
                        markets = raw.markets,
                        origin = ItemSourceOrigin.USER_AI_SAVED,
                    ),
                )
                typeUpper.contains("MILESTONE") || typeUpper.contains("OCCASION") -> GeminiSuggestedCatalogItem(
                    suggestionId = suggestionId,
                    kind = GeminiSuggestionKind.MILESTONE_OCCASION,
                    milestone = MilestoneGuideItem(
                        id = suggestionId,
                        title = title,
                        emotionalMeaning = subtitle,
                        tags = raw.tags,
                        markets = raw.markets,
                        origin = ItemSourceOrigin.USER_AI_SAVED,
                    ),
                )
                else -> GeminiSuggestedCatalogItem(
                    suggestionId = suggestionId,
                    kind = GeminiSuggestionKind.GIFT_COMBO,
                    giftCombo = GiftComboItem(
                        id = suggestionId,
                        title = title,
                        summary = subtitle,
                        recipient = recipient,
                        budgetTier = budgetTier,
                        minVnd = raw.minVnd,
                        maxVnd = raw.maxVnd,
                        interestTags = raw.tags,
                        markets = raw.markets,
                        origin = ItemSourceOrigin.USER_AI_SAVED,
                    ),
                )
            }
        }

        return GeminiQaResponse(
            answerMarkdown = parsed.answerMarkdown,
            suggestions = suggestions,
            followUpPrompts = parsed.followUpPrompts,
            modelUsed = modelId,
        )
    }

    fun mapHttpError(statusCode: Int, isEnglish: Boolean): ByokTestResult {
        return when (statusCode) {
            400 -> ByokTestResult(
                success = false,
                modelId = "",
                latencyMs = 0L,
                errorCode = ByokErrorCode.PARSE_ERROR,
                messageVi = "Yêu cầu không hợp lệ (HTTP 400). Hãy kiểm tra lại mô hình hoặc cú pháp.",
                messageEn = "Bad request (HTTP 400). Please check model or syntax.",
            )
            401, 403 -> ByokTestResult(
                success = false,
                modelId = "",
                latencyMs = 0L,
                errorCode = ByokErrorCode.INVALID_KEY_OR_PERMISSION,
                messageVi = "Khóa API không hợp lệ hoặc thiếu quyền truy cập (HTTP $statusCode).",
                messageEn = "Invalid API key or permission denied (HTTP $statusCode).",
            )
            404 -> ByokTestResult(
                success = false,
                modelId = "",
                latencyMs = 0L,
                errorCode = ByokErrorCode.MODEL_NOT_FOUND,
                messageVi = "Mô hình Gemini không tìm thấy (HTTP 404). Hãy chọn mô hình khác.",
                messageEn = "Gemini model not found (HTTP 404). Please select another model.",
            )
            429 -> ByokTestResult(
                success = false,
                modelId = "",
                latencyMs = 0L,
                errorCode = ByokErrorCode.RATE_LIMITED,
                messageVi = "Đã vượt quá hạn mức gọi Google Gemini (HTTP 429). Vui lòng thử lại sau.",
                messageEn = "Rate limit exceeded for Google Gemini (HTTP 429). Please try again later.",
            )
            in 500..599 -> ByokTestResult(
                success = false,
                modelId = "",
                latencyMs = 0L,
                errorCode = ByokErrorCode.NETWORK_ERROR,
                messageVi = "Máy chủ Google Gemini gặp sự cố tạm thời (HTTP $statusCode).",
                messageEn = "Google Gemini server error (HTTP $statusCode).",
            )
            else -> ByokTestResult(
                success = false,
                modelId = "",
                latencyMs = 0L,
                errorCode = ByokErrorCode.UNKNOWN,
                messageVi = "Lỗi kết nối Google Gemini (HTTP $statusCode).",
                messageEn = "Google Gemini connection error (HTTP $statusCode).",
            )
        }
    }
}
