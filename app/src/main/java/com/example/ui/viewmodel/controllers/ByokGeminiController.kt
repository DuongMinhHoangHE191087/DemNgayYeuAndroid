package com.example.ui.viewmodel.controllers

import com.example.data.ai.BackendAiGiftClient
import com.example.data.ai.BackendGiftQaOutcome
import com.example.data.ai.BackendGiftQaRequest
import com.example.data.ai.BackendGiftSuggestion
import com.example.data.ai.GiftQaTurnPayload
import com.example.data.ai.LocalGeminiApiKeyStore
import com.example.shared.ai.ByokErrorCode
import com.example.shared.ai.ByokTestResult
import com.example.shared.ai.DirectGeminiGateway
import com.example.shared.ai.GeminiChatTurn
import com.example.shared.ai.GeminiQaRequest
import com.example.shared.ai.GeminiQaResponse
import com.example.shared.ai.GeminiSuggestedCatalogItem
import com.example.shared.ai.GeminiSuggestionKind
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
import com.example.shared.dossier.PartnerDossier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class GeminiAssistantMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String,
    val content: String,
    val suggestions: List<GeminiSuggestedCatalogItem> = emptyList(),
    val followUpPrompts: List<String> = emptyList(),
    val timestampMs: Long = System.currentTimeMillis(),
)

/**
 * Controller orchestrating Gift Q&A & BYOK Gemini state: prefers hardened `app-backend` Server AI
 * (no API key needed) when enabled, and falls back smoothly to user BYOK Gemini key when Server AI
 * is turned off or quota-limited.
 */
class ByokGeminiController(
    private val keyStore: LocalGeminiApiKeyStore,
    private val directGateway: DirectGeminiGateway,
    private val onSaveIdeaToCatalog: (suspend (GeminiSuggestedCatalogItem) -> Unit)? = null,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val backendAiGiftClient: BackendAiGiftClient? = null,
    private val serverAiAvailableProvider: () -> Boolean = { false },
    private val allowByokFallbackProvider: () -> Boolean = { true },
) {
    val hasApiKey: StateFlow<Boolean> = keyStore.hasKeyFlow
    val maskedPreview: StateFlow<String> = keyStore.maskedPreviewFlow
    val selectedModel: StateFlow<String> = keyStore.selectedModelFlow

    val isServerAiModeActive: Boolean
        get() = backendAiGiftClient?.isConfigured() == true && serverAiAvailableProvider()

    private val _lastQuotaRemaining = MutableStateFlow<Int?>(null)
    val lastQuotaRemaining: StateFlow<Int?> = _lastQuotaRemaining.asStateFlow()

    private val _isTesting = MutableStateFlow(false)
    val isTesting: StateFlow<Boolean> = _isTesting.asStateFlow()

    private val _testResult = MutableStateFlow<ByokTestResult?>(null)
    val testResult: StateFlow<ByokTestResult?> = _testResult.asStateFlow()

    private val _isAsking = MutableStateFlow(false)
    val isAsking: StateFlow<Boolean> = _isAsking.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<GeminiAssistantMessage>>(emptyList())
    val chatMessages: StateFlow<List<GeminiAssistantMessage>> = _chatMessages.asStateFlow()

    private val _savedSuggestionIds = MutableStateFlow<Set<String>>(emptySet())
    val savedSuggestionIds: StateFlow<Set<String>> = _savedSuggestionIds.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun saveApiKey(key: String) {
        keyStore.saveApiKey(key)
        _testResult.value = null
    }

    fun clearApiKey() {
        keyStore.clearApiKey()
        _testResult.value = null
        _chatMessages.value = emptyList()
    }

    fun selectModel(modelId: String) {
        keyStore.saveSelectedModel(modelId)
    }

    fun clearTestResult() {
        _testResult.value = null
    }

    fun clearError() {
        _errorMessage.value = null
    }

    suspend fun testConnection(): ByokTestResult {
        val key = keyStore.getApiKey()
        if (key.isNullOrBlank()) {
            val emptyResult = ByokTestResult(
                success = false,
                modelId = keyStore.getSelectedModel(),
                latencyMs = 0L,
                errorCode = ByokErrorCode.EMPTY_KEY,
                messageVi = "Vui lòng nhập API key của bạn trước khi kiểm tra",
                messageEn = "Please enter your API key before testing",
            )
            _testResult.value = emptyResult
            return emptyResult
        }

        _isTesting.value = true
        _testResult.value = null
        return try {
            val modelId = keyStore.getSelectedModel()
            val result = directGateway.testConnection(key, modelId)
            _testResult.value = result
            if (result.success) {
                keyStore.markVerified(clock())
            }
            result
        } catch (e: Exception) {
            val err = ByokTestResult(
                success = false,
                modelId = keyStore.getSelectedModel(),
                latencyMs = 0L,
                errorCode = ByokErrorCode.NETWORK_ERROR,
                messageVi = "Không thể kết nối: ${e.localizedMessage ?: "Lỗi mạng"}",
                messageEn = "Connection failed: ${e.localizedMessage ?: "Network error"}",
            )
            _testResult.value = err
            err
        } finally {
            _isTesting.value = false
        }
    }

    suspend fun askAssistant(
        question: String,
        dossier: PartnerDossier = PartnerDossier(),
        loveDays: Int = 0,
        occasionTitle: String = "",
        isEnglish: Boolean = false,
    ): GeminiQaResponse? {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return null

        val useServerFirst = isServerAiModeActive
        val byokKey = keyStore.getApiKey()?.trim()?.takeIf { it.isNotEmpty() }
        if (!useServerFirst && byokKey == null) {
            _errorMessage.value = if (isEnglish) {
                "Server AI is currently off or requires sign-in. Enter your personal Gemini API key in Settings for offline/BYOK mode."
            } else {
                "AI máy chủ đang tạm tắt hoặc cần đăng nhập. Hãy nhập Gemini API key cá nhân trong Cài đặt để tiếp tục."
            }
            return null
        }

        val priorTurns = _chatMessages.value.takeLast(4).map {
            GiftQaTurnPayload(role = if (it.role == "model") "model" else "user", text = it.content)
        }
        val userMsg = GeminiAssistantMessage(
            role = "user",
            content = trimmed,
            timestampMs = clock(),
        )
        _chatMessages.value = _chatMessages.value + userMsg

        _isAsking.value = true
        _errorMessage.value = null
        return try {
            if (useServerFirst && backendAiGiftClient != null) {
                val serverReq = BackendGiftQaRequest(
                    language = if (isEnglish) "en" else "vi",
                    question = trimmed,
                    occasion = occasionTitle,
                    budgetMaxVnd = dossier.budgetMaxVnd.takeIf { it > 0L },
                    loveDays = loveDays.coerceAtLeast(0),
                    interests = dossier.interestCategories.toList(),
                    allergies = dossier.foodAndCare.allergies,
                    dislikes = dossier.foodAndCare.dislikesOrTaboos,
                    history = priorTurns,
                )
                when (val outcome = backendAiGiftClient.askGiftQuestion(serverReq)) {
                    is BackendGiftQaOutcome.Success -> {
                        val qa = outcome.result
                        _lastQuotaRemaining.value = qa.remainingQuota
                        val mapped = qa.suggestions.mapIndexed { idx, s ->
                            mapBackendSuggestion(s, idx, clock())
                        }
                        val resp = GeminiQaResponse(
                            answerMarkdown = qa.answerText,
                            suggestions = mapped,
                            followUpPrompts = qa.followUpPrompts,
                            modelUsed = "server_ai",
                        )
                        _chatMessages.value = _chatMessages.value + GeminiAssistantMessage(
                            role = "model",
                            content = resp.answerMarkdown,
                            suggestions = resp.suggestions,
                            followUpPrompts = resp.followUpPrompts,
                            timestampMs = clock(),
                        )
                        return resp
                    }
                    is BackendGiftQaOutcome.GuardrailRejected -> {
                        _errorMessage.value = if (isEnglish) {
                            "Only gift, date planning, and love-note questions are supported here."
                        } else {
                            "Trợ lý chỉ hỗ trợ câu hỏi về quà tặng, hẹn hò và lời chúc cho cặp đôi."
                        }
                        return null
                    }
                    is BackendGiftQaOutcome.ServerAiDisabled,
                    is BackendGiftQaOutcome.QuotaExceeded,
                    is BackendGiftQaOutcome.Unavailable -> {
                        if (byokKey == null || !allowByokFallbackProvider()) {
                            _errorMessage.value = when (outcome) {
                                is BackendGiftQaOutcome.QuotaExceeded -> if (isEnglish) {
                                    "Daily server AI quota reached. Add your personal Gemini API key in Settings to continue."
                                } else {
                                    "Bạn đã hết lượt AI máy chủ hôm nay. Thêm API key Gemini cá nhân trong Cài đặt để tiếp tục không giới hạn."
                                }
                                else -> if (isEnglish) {
                                    "Server AI is temporarily unavailable. Add a personal Gemini API key in Settings to switch to BYOK mode."
                                } else {
                                    "AI máy chủ đang tạm tắt hoặc gián đoạn. Nhập API key Gemini cá nhân trong Cài đặt để dùng ngay."
                                }
                            }
                            return null
                        }
                    }
                }
            }

            if (byokKey == null || !allowByokFallbackProvider()) {
                _errorMessage.value = if (isEnglish) "No API key configured" else "Chưa cài đặt API key"
                return null
            }

            val history = _chatMessages.value.takeLast(6).map {
                GeminiChatTurn(role = it.role, text = it.content)
            }
            val request = GeminiQaRequest(
                question = trimmed,
                dossier = dossier,
                loveDays = loveDays,
                occasionTitle = occasionTitle,
                isEnglish = isEnglish,
                history = history,
            )
            val modelId = keyStore.getSelectedModel()
            val response = directGateway.askLoveAssistant(apiKey = byokKey, modelId = modelId, request = request)
            val modelMsg = GeminiAssistantMessage(
                role = "model",
                content = response.answerMarkdown,
                suggestions = response.suggestions,
                followUpPrompts = response.followUpPrompts,
                timestampMs = clock(),
            )
            _chatMessages.value = _chatMessages.value + modelMsg
            response
        } catch (e: Exception) {
            _errorMessage.value = e.localizedMessage ?: "Error contacting Gemini"
            null
        } finally {
            _isAsking.value = false
        }
    }

    private fun mapBackendSuggestion(
        s: BackendGiftSuggestion,
        idx: Int,
        nowMs: Long,
    ): GeminiSuggestedCatalogItem {
        val id = "srv_qa_${nowMs}_${idx + 1}"
        val title = LocalizedText(vi = s.title, en = s.title)
        val subtitle = LocalizedText(
            vi = s.subtitle.ifBlank { s.reason },
            en = s.subtitle.ifBlank { s.reason },
        )
        val cost = s.estimatedCostVnd.coerceAtLeast(0L)
        val budgetTier = when {
            cost in 1L..299_999L -> BudgetTier.UNDER_300K
            cost in 300_000L..800_000L -> BudgetTier.MID_300K_800K
            cost in 800_001L..2_000_000L -> BudgetTier.PREMIUM_800K_2M
            cost > 2_000_000L -> BudgetTier.LUXURY_2M_PLUS
            else -> BudgetTier.MID_300K_800K
        }
        return when (s.category.uppercase()) {
            "COUPLE_ITEM" -> GeminiSuggestedCatalogItem(
                suggestionId = id,
                kind = GeminiSuggestionKind.COUPLE_ITEM,
                coupleItem = CoupleItemEntry(
                    id = id,
                    title = title,
                    subtitle = subtitle,
                    subtlety = SubtletyLevel.SUBTLE_EVERYDAY,
                    budgetTier = budgetTier,
                    minVnd = cost,
                    maxVnd = cost,
                    origin = ItemSourceOrigin.USER_AI_SAVED,
                ),
            )
            "DINING_SPOT" -> GeminiSuggestedCatalogItem(
                suggestionId = id,
                kind = GeminiSuggestionKind.DINING_SPOT,
                diningSpot = DiningSpotIdea(
                    id = id,
                    title = title,
                    cuisineCategory = subtitle,
                    ambience = LocalizedText(vi = s.reason, en = s.reason),
                    budgetTier = budgetTier,
                    minVnd = cost,
                    maxVnd = cost,
                    origin = ItemSourceOrigin.USER_AI_SAVED,
                ),
            )
            "OUTING_TREND" -> GeminiSuggestedCatalogItem(
                suggestionId = id,
                kind = GeminiSuggestionKind.OUTING_TREND,
                outingTrend = OutingTrendIdea(
                    id = id,
                    title = title,
                    trendSource = "InLove Gift AI",
                    vibeSummary = subtitle,
                    budgetTier = budgetTier,
                    minVnd = cost,
                    maxVnd = cost,
                    origin = ItemSourceOrigin.USER_AI_SAVED,
                ),
            )
            "MILESTONE_OCCASION" -> GeminiSuggestedCatalogItem(
                suggestionId = id,
                kind = GeminiSuggestionKind.MILESTONE_OCCASION,
                milestone = MilestoneGuideItem(
                    id = id,
                    title = title,
                    emotionalMeaning = subtitle,
                    origin = ItemSourceOrigin.USER_AI_SAVED,
                ),
            )
            else -> GeminiSuggestedCatalogItem(
                suggestionId = id,
                kind = GeminiSuggestionKind.GIFT_COMBO,
                giftCombo = GiftComboItem(
                    id = id,
                    title = title,
                    summary = subtitle,
                    recipient = RecipientTarget.ANY,
                    budgetTier = budgetTier,
                    minVnd = cost,
                    maxVnd = cost,
                    origin = ItemSourceOrigin.USER_AI_SAVED,
                ),
            )
        }
    }

    suspend fun saveSuggestionToCatalog(
        item: GeminiSuggestedCatalogItem,
        catalogController: DynamicCatalogController? = null,
    ): Boolean {
        return try {
            if (catalogController != null) {
                catalogController.saveAiSuggestedItem(item)
            } else {
                onSaveIdeaToCatalog?.invoke(item)
            }
            _savedSuggestionIds.value = _savedSuggestionIds.value + item.suggestionId
            true
        } catch (e: Exception) {
            _errorMessage.value = e.localizedMessage
            false
        }
    }

    fun isSuggestionSaved(suggestionId: String): Boolean =
        _savedSuggestionIds.value.contains(suggestionId)

    fun resetChat() {
        _chatMessages.value = emptyList()
        _errorMessage.value = null
    }
}
