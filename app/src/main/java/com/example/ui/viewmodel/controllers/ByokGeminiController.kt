package com.example.ui.viewmodel.controllers

import com.example.data.ai.LocalGeminiApiKeyStore
import com.example.shared.ai.ByokErrorCode
import com.example.shared.ai.ByokTestResult
import com.example.shared.ai.DirectGeminiGateway
import com.example.shared.ai.GeminiChatTurn
import com.example.shared.ai.GeminiQaRequest
import com.example.shared.ai.GeminiQaResponse
import com.example.shared.ai.GeminiSuggestedCatalogItem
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
 * Controller orchestrating BYOK Gemini state: key management, connection testing,
 * interactive romantic Q&A, and 1-tap idea saving into user catalog.
 */
class ByokGeminiController(
    private val keyStore: LocalGeminiApiKeyStore,
    private val directGateway: DirectGeminiGateway,
    private val onSaveIdeaToCatalog: (suspend (GeminiSuggestedCatalogItem) -> Unit)? = null,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    val hasApiKey: StateFlow<Boolean> = keyStore.hasKeyFlow
    val maskedPreview: StateFlow<String> = keyStore.maskedPreviewFlow
    val selectedModel: StateFlow<String> = keyStore.selectedModelFlow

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
        val key = keyStore.getApiKey()
        if (key.isNullOrBlank()) {
            _errorMessage.value = if (isEnglish) "No API key configured" else "Chưa cài đặt API key"
            return null
        }

        val userMsg = GeminiAssistantMessage(
            role = "user",
            content = trimmed,
            timestampMs = clock(),
        )
        _chatMessages.value = _chatMessages.value + userMsg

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

        _isAsking.value = true
        _errorMessage.value = null
        return try {
            val modelId = keyStore.getSelectedModel()
            val response = directGateway.askLoveAssistant(key, modelId, request)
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
