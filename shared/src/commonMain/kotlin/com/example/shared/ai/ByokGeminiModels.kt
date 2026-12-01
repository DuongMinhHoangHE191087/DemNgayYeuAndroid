package com.example.shared.ai

import com.example.shared.catalog.CoupleItemEntry
import com.example.shared.catalog.DiningSpotIdea
import com.example.shared.catalog.GiftComboItem
import com.example.shared.catalog.MilestoneGuideItem
import com.example.shared.catalog.OutingTrendIdea
import com.example.shared.dossier.PartnerDossier
import com.example.shared.dossier.PartnerInterestCatalog
import kotlinx.serialization.Serializable

@Serializable
data class ByokGeminiConfig(
    val apiKey: String = "",
    val modelId: String = GeminiModelCatalog.DEFAULT_MODEL_ID,
    val customPrompt: String = "",
    val isEnabled: Boolean = true,
)

@Serializable
data class GeminiModelOption(
    val id: String,
    val displayName: String,
    val taglineVi: String,
    val taglineEn: String,
    val recommended: Boolean = false,
)

object GeminiModelCatalog {
    const val DEFAULT_MODEL_ID: String = "gemini-2.5-flash"

    val MODELS: List<GeminiModelOption> = listOf(
        GeminiModelOption(
            id = "gemini-2.5-flash",
            displayName = "Gemini 2.5 Flash",
            taglineVi = "Cân bằng tốc độ & sáng tạo (Khuyên dùng)",
            taglineEn = "Balanced speed & reasoning (Recommended)",
            recommended = true,
        ),
        GeminiModelOption(
            id = "gemini-2.5-flash-lite",
            displayName = "Gemini 2.5 Flash-Lite",
            taglineVi = "Phản hồi siêu nhanh, tiết kiệm quota",
            taglineEn = "Ultra-fast response, economical quota",
        ),
        GeminiModelOption(
            id = "gemini-2.5-pro",
            displayName = "Gemini 2.5 Pro",
            taglineVi = "Lý luận sâu sắc, ý tưởng phức tạp",
            taglineEn = "Deep reasoning for complex romance ideas",
        ),
    )

    private val MODEL_ID_REGEX = Regex("^[a-zA-Z0-9._-]{3,64}$")

    fun sanitizeModelId(raw: String): String {
        val trimmed = raw.trim()
        return if (MODEL_ID_REGEX.matches(trimmed)) trimmed else DEFAULT_MODEL_ID
    }

    fun maskApiKey(rawKey: String?): String {
        if (rawKey.isNullOrBlank()) return ""
        val trimmed = rawKey.trim()
        return if (trimmed.length >= 12) {
            "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
        } else {
            "••••"
        }
    }
}

@Serializable
enum class ByokErrorCode {
    EMPTY_KEY,
    INVALID_KEY_OR_PERMISSION,
    MODEL_NOT_FOUND,
    RATE_LIMITED,
    NETWORK_ERROR,
    PARSE_ERROR,
    UNKNOWN,
}

@Serializable
data class ByokTestResult(
    val success: Boolean,
    val modelId: String,
    val latencyMs: Long,
    val errorCode: ByokErrorCode? = null,
    val messageVi: String,
    val messageEn: String,
)

@Serializable
data class GeminiChatTurn(
    val role: String,
    val text: String,
)

@Serializable
enum class GeminiSuggestionKind {
    GIFT_COMBO,
    COUPLE_ITEM,
    DINING_SPOT,
    OUTING_TREND,
    MILESTONE_OCCASION,
}

@Serializable
data class GeminiSuggestedCatalogItem(
    val suggestionId: String,
    val kind: GeminiSuggestionKind,
    val giftCombo: GiftComboItem? = null,
    val coupleItem: CoupleItemEntry? = null,
    val diningSpot: DiningSpotIdea? = null,
    val outingTrend: OutingTrendIdea? = null,
    val milestone: MilestoneGuideItem? = null,
)

@Serializable
data class GeminiIdeaSuggestion(
    val type: String,
    val title: String,
    val subtitle: String = "",
    val details: String = "",
    val tags: List<String> = emptyList(),
    val estimatedBudget: String = "",
    val recipient: String = "ANY",
    val market: String = "VN",
)

@Serializable
data class GeminiQaRequest(
    val question: String,
    val marketCode: String = "VN",
    val dossier: PartnerDossier = PartnerDossier(),
    val loveDays: Int = 0,
    val occasionTitle: String = "",
    val isEnglish: Boolean = false,
    val history: List<GeminiChatTurn> = emptyList(),
)

@Serializable
data class GeminiQaResponse(
    val answerMarkdown: String,
    val suggestions: List<GeminiSuggestedCatalogItem> = emptyList(),
    val followUpPrompts: List<String> = emptyList(),
    val modelUsed: String = "",
)

interface DirectGeminiGateway {
    suspend fun testConnection(apiKey: String, modelId: String): ByokTestResult
    suspend fun generateGiftAdvice(apiKey: String, modelId: String, request: AiGiftRequest): AiGiftAdviceBundle
    suspend fun askLoveAssistant(apiKey: String, modelId: String, request: GeminiQaRequest): GeminiQaResponse

    suspend fun testConnection(apiKey: String): Result<Boolean> {
        val res = testConnection(apiKey, GeminiModelCatalog.DEFAULT_MODEL_ID)
        return if (res.success) Result.success(true) else Result.failure(Exception(res.messageEn))
    }

    suspend fun askAssistant(
        apiKey: String,
        modelId: String,
        prompt: String,
        dossierSummary: String?,
    ): Result<Pair<String, List<GeminiIdeaSuggestion>>> {
        val req = GeminiQaRequest(
            question = prompt,
            dossier = PartnerDossier(freeformLikes = dossierSummary ?: ""),
        )
        return runCatching {
            val response = askLoveAssistant(apiKey, modelId, req)
            val converted = response.suggestions.map { item ->
                when (item.kind) {
                    GeminiSuggestionKind.GIFT_COMBO -> GeminiIdeaSuggestion(
                        type = "GIFT_COMBO",
                        title = item.giftCombo?.title?.resolve(false) ?: "",
                        subtitle = item.giftCombo?.summary?.resolve(false) ?: "",
                        details = item.giftCombo?.whyItWorks?.resolve(false) ?: "",
                        tags = item.giftCombo?.interestTags ?: emptyList(),
                        estimatedBudget = item.giftCombo?.budgetTier?.name ?: "",
                    )
                    GeminiSuggestionKind.COUPLE_ITEM -> GeminiIdeaSuggestion(
                        type = "COUPLE_ITEM",
                        title = item.coupleItem?.title?.resolve(false) ?: "",
                        subtitle = item.coupleItem?.subtitle?.resolve(false) ?: "",
                        details = item.coupleItem?.whyCouplesLoveIt?.resolve(false) ?: "",
                        tags = item.coupleItem?.interestTags ?: emptyList(),
                        estimatedBudget = item.coupleItem?.budgetTier?.name ?: "",
                    )
                    GeminiSuggestionKind.DINING_SPOT -> GeminiIdeaSuggestion(
                        type = "DINING_SPOT",
                        title = item.diningSpot?.title?.resolve(false) ?: "",
                        subtitle = item.diningSpot?.cuisineCategory?.resolve(false) ?: "",
                        details = item.diningSpot?.ambience?.resolve(false) ?: "",
                        tags = item.diningSpot?.dietaryTags ?: emptyList(),
                        estimatedBudget = item.diningSpot?.budgetTier?.name ?: "",
                    )
                    GeminiSuggestionKind.OUTING_TREND -> GeminiIdeaSuggestion(
                        type = "OUTING_TREND",
                        title = item.outingTrend?.title?.resolve(false) ?: "",
                        subtitle = item.outingTrend?.vibeSummary?.resolve(false) ?: "",
                        details = item.outingTrend?.prepTips?.resolve(false) ?: "",
                        tags = item.outingTrend?.interestTags ?: emptyList(),
                        estimatedBudget = item.outingTrend?.budgetTier?.name ?: "",
                    )
                    GeminiSuggestionKind.MILESTONE_OCCASION -> GeminiIdeaSuggestion(
                        type = "MILESTONE_OCCASION",
                        title = item.milestone?.title?.resolve(false) ?: "",
                        subtitle = item.milestone?.emotionalMeaning?.resolve(false) ?: "",
                        details = item.milestone?.prepChecklist?.firstOrNull()?.resolve(false) ?: "",
                        tags = item.milestone?.tags ?: emptyList(),
                        estimatedBudget = "",
                    )
                }
            }
            response.answerMarkdown to converted
        }
    }
}

object ByokGeminiPromptBuilder {

    fun buildDossierSummary(dossier: PartnerDossier, isEnglish: Boolean): String = buildString {
        if (dossier.nickname.isNotBlank()) {
            append(if (isEnglish) "Partner: ${dossier.nickname}. " else "Tên gọi thân mật: ${dossier.nickname}. ")
        }
        if (dossier.loveLanguages.isNotEmpty()) {
            val langs = dossier.loveLanguages.joinToString { if (isEnglish) it.titleEn else it.titleVi }
            append(if (isEnglish) "Love languages: $langs. " else "Ngôn ngữ tình yêu: $langs. ")
        }
        if (dossier.interestCategories.isNotEmpty()) {
            val cats = dossier.interestCategories.mapNotNull { PartnerInterestCatalog.metaFor(it) }
                .joinToString { if (isEnglish) it.labelEn else it.labelVi }
            append(if (isEnglish) "Interests: $cats. " else "Sở thích: $cats. ")
        }
        if (dossier.foodAndCare.allergies.isNotEmpty()) {
            val allergies = dossier.foodAndCare.allergies.joinToString()
            append(if (isEnglish) "CRITICAL ALLERGIES TO AVOID: $allergies. " else "DỊ ỨNG BẮT BUỘC TRÁNH: $allergies. ")
        }
        if (dossier.foodAndCare.dislikesOrTaboos.isNotEmpty()) {
            val dislikes = dossier.foodAndCare.dislikesOrTaboos.joinToString()
            append(if (isEnglish) "Dislikes/Taboos: $dislikes. " else "Kiêng kỵ/Không thích: $dislikes. ")
        }
        if (dossier.freeformLikes.isNotBlank()) {
            append(if (isEnglish) "Notes: ${dossier.freeformLikes}. " else "Ghi chú thêm: ${dossier.freeformLikes}. ")
        }
    }

    fun buildSystemPrompt(request: GeminiQaRequest): String {
        val lang = if (request.isEnglish) "English" else "Vietnamese"
        val dossierSummary = buildDossierSummary(request.dossier, request.isEnglish)
        return """
You are InLove's Romantic Concierge & Dating Advisor.
Language: $lang. Market: ${request.marketCode}.
${if (request.loveDays > 0) "Relationship duration: ${request.loveDays} days in love. " else ""}
${if (request.occasionTitle.isNotBlank()) "Target Occasion: ${request.occasionTitle}. " else ""}
Partner Profile: $dossierSummary

Guidelines:
1. Provide thoughtful, warm, culturally-sensitive dating, dining, milestone, and gift advice.
2. NEVER suggest any food, flower, or gift that conflicts with stated partner allergies or dislikes.
3. Your response MUST be valid JSON conforming strictly to the requested schema.
4. Provide structured suggestions whenever recommending specific gifts, couple items, dining spots, or date ideas so the user can save them directly to their catalog.
""".trimIndent()
    }
}
