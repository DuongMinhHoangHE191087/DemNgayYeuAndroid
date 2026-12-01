package com.example.shared.ai.fakes

import com.example.shared.ai.AdviceSource
import com.example.shared.ai.AiGiftAdviceBundle
import com.example.shared.ai.AiGiftRequest
import com.example.shared.ai.ByokErrorCode
import com.example.shared.ai.ByokTestResult
import com.example.shared.ai.DirectGeminiGateway
import com.example.shared.ai.GeminiQaRequest
import com.example.shared.ai.GeminiQaResponse
import com.example.shared.ai.GeminiSuggestedCatalogItem
import com.example.shared.ai.GeminiSuggestionKind
import com.example.shared.ai.RichGiftRecommendation
import com.example.shared.catalog.BudgetTier
import com.example.shared.catalog.GiftComboItem
import com.example.shared.catalog.ItemSourceOrigin
import com.example.shared.catalog.LocalizedText
import com.example.shared.catalog.RecipientTarget

class FakeDirectGeminiGateway(
    var shouldSucceed: Boolean = true,
    var simulatedLatencyMs: Long = 42L,
    var mockAdviceBundle: AiGiftAdviceBundle? = null,
    var mockQaResponse: GeminiQaResponse? = null,
) : DirectGeminiGateway {

    override suspend fun testConnection(apiKey: String, modelId: String): ByokTestResult {
        if (apiKey.isBlank()) {
            return ByokTestResult(
                success = false,
                modelId = modelId,
                latencyMs = 0L,
                errorCode = ByokErrorCode.EMPTY_KEY,
                messageVi = "Khóa API không được để trống",
                messageEn = "API key cannot be empty",
            )
        }
        if (!shouldSucceed) {
            return ByokTestResult(
                success = false,
                modelId = modelId,
                latencyMs = simulatedLatencyMs,
                errorCode = ByokErrorCode.INVALID_KEY_OR_PERMISSION,
                messageVi = "Khóa API không hợp lệ hoặc thiếu quyền",
                messageEn = "Invalid API key or permission denied",
            )
        }
        return ByokTestResult(
            success = true,
            modelId = modelId,
            latencyMs = simulatedLatencyMs,
            errorCode = null,
            messageVi = "Kết nối Google Gemini thành công!",
            messageEn = "Google Gemini connection successful!",
        )
    }

    override suspend fun generateGiftAdvice(apiKey: String, modelId: String, request: AiGiftRequest): AiGiftAdviceBundle {
        mockAdviceBundle?.let { return it }
        if (!shouldSucceed || apiKey.isBlank()) {
            throw IllegalStateException("Simulated BYOK failure")
        }
        return AiGiftAdviceBundle(
            source = AdviceSource.BYOK_DIRECT_GEMINI,
            occasionId = request.occasionId,
            occasionTitle = request.occasionTitle,
            summaryHeadline = "Gợi ý quà tặng từ cá nhân hóa Gemini BYOK",
            recommendations = listOf(
                RichGiftRecommendation(
                    id = "byok_rec_1",
                    title = "Set nến thơm & hoa khô lãng mạn",
                    category = "scents",
                    priceRangeLabel = "350k - 500k",
                    estimatedMinVnd = 350_000L,
                    estimatedMaxVnd = 500_000L,
                    matchScore = 95,
                    reason = "Mùi hương dịu nhẹ phù hợp gu tinh tế",
                    preparationPlan = "Đặt trước 2 ngày",
                ),
            ),
            loveNotes = emptyList(),
            tabooWarnings = emptyList(),
            prepTimeline = listOf("Chuẩn bị trước 3 ngày"),
            usedFreeAllowance = false,
            remainingFreeAllowance = null,
            generatedAtEpochMs = 1700000000000L,
        )
    }

    override suspend fun askLoveAssistant(apiKey: String, modelId: String, request: GeminiQaRequest): GeminiQaResponse {
        mockQaResponse?.let { return it }
        if (!shouldSucceed || apiKey.isBlank()) {
            throw IllegalStateException("Simulated Gemini Q&A failure")
        }
        return GeminiQaResponse(
            answerMarkdown = "Đây là gợi ý buổi hẹn hò lãng mạn dành cho hai bạn!",
            suggestions = listOf(
                GeminiSuggestedCatalogItem(
                    suggestionId = "sug_fake_1",
                    kind = GeminiSuggestionKind.GIFT_COMBO,
                    giftCombo = GiftComboItem(
                        id = "ai_combo_1",
                        title = LocalizedText(vi = "Bó hoa tulip pastel kèm thiệp tay", en = "Pastel tulips with handwritten card"),
                        summary = LocalizedText(vi = "Tinh tế & ngọt ngào", en = "Sweet & delicate"),
                        recipient = RecipientTarget.FOR_HER,
                        budgetTier = BudgetTier.MID_300K_800K,
                        origin = ItemSourceOrigin.USER_AI_SAVED,
                    ),
                ),
            ),
            followUpPrompts = listOf("Gợi ý thêm quán ăn gần đó", "Cần chuẩn bị gì trước?"),
            modelUsed = modelId,
        )
    }
}
