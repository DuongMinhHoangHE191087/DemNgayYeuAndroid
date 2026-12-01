package com.example.ui.viewmodel.controllers

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.FallbackAesGcmCipher
import com.example.data.ai.LocalGeminiApiKeyStore
import com.example.shared.ai.ByokErrorCode
import com.example.shared.ai.GeminiModelCatalog
import com.example.shared.ai.GeminiQaResponse
import com.example.shared.ai.GeminiSuggestedCatalogItem
import com.example.shared.ai.GeminiSuggestionKind
import com.example.shared.ai.fakes.FakeDirectGeminiGateway
import com.example.shared.catalog.GiftComboItem
import com.example.shared.catalog.LocalizedText
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ByokGeminiControllerTest {

    private lateinit var prefs: SharedPreferences
    private lateinit var keyStore: LocalGeminiApiKeyStore
    private lateinit var fakeGateway: FakeDirectGeminiGateway
    private lateinit var controller: ByokGeminiController
    private val savedItems = mutableListOf<GeminiSuggestedCatalogItem>()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        prefs = context.getSharedPreferences("test_byok_gemini_controller", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        keyStore = LocalGeminiApiKeyStore(
            prefs = prefs,
            cipher = FallbackAesGcmCipher(),
            clock = { 1_700_000_000_000L },
        )
        fakeGateway = FakeDirectGeminiGateway()
        savedItems.clear()

        controller = ByokGeminiController(
            keyStore = keyStore,
            directGateway = fakeGateway,
            onSaveIdeaToCatalog = { savedItems.add(it) },
            clock = { 1_700_000_000_000L },
        )
    }

    @Test
    fun testInitialEmptyState() {
        assertFalse(controller.hasApiKey.value)
        assertEquals("", controller.maskedPreview.value)
        assertEquals(GeminiModelCatalog.DEFAULT_MODEL_ID, controller.selectedModel.value)
        assertFalse(controller.isTesting.value)
        assertNull(controller.testResult.value)
        assertTrue(controller.chatMessages.value.isEmpty())
    }

    @Test
    fun testSaveAndClearApiKey() {
        val testKey = "AIzaSyD-1234567890abcdefghijklmnopqrstuv"
        controller.saveApiKey(testKey)

        assertTrue(controller.hasApiKey.value)
        assertTrue(controller.maskedPreview.value.startsWith("AIza"))
        assertTrue(controller.maskedPreview.value.endsWith("stuv"))

        controller.clearApiKey()
        assertFalse(controller.hasApiKey.value)
        assertEquals("", controller.maskedPreview.value)
    }

    @Test
    fun testSelectModel() {
        controller.selectModel("gemini-2.5-pro")
        assertEquals("gemini-2.5-pro", controller.selectedModel.value)
    }

    @Test
    fun testConnectionTestWithoutKeyFails() = runBlocking {
        val result = controller.testConnection()
        assertFalse(result.success)
        assertEquals(ByokErrorCode.EMPTY_KEY, result.errorCode)
        assertNotNull(controller.testResult.value)
    }

    @Test
    fun testConnectionTestWithValidKeySucceeds() = runBlocking {
        controller.saveApiKey("AIzaSyD-1234567890abcdefghijklmnopqrstuv")
        val result = controller.testConnection()
        assertTrue(result.success)
        assertEquals(42L, result.latencyMs)
        assertEquals(result, controller.testResult.value)
    }

    @Test
    fun testAskAssistantAndSaveStructuredSuggestion() = runBlocking {
        controller.saveApiKey("AIzaSyD-1234567890abcdefghijklmnopqrstuv")

        val suggestion = GeminiSuggestedCatalogItem(
            suggestionId = "sug_romantic_dinner",
            kind = GeminiSuggestionKind.GIFT_COMBO,
            giftCombo = GiftComboItem(
                id = "ai_gift_1",
                title = LocalizedText(vi = "Bữa tối lãng mạn", en = "Romantic dinner"),
                summary = LocalizedText(vi = "Ăn tối ven sông", en = "Riverside dining"),
            ),
        )

        fakeGateway.mockQaResponse = GeminiQaResponse(
            answerMarkdown = "Dưới đây là một số ý tưởng hẹn hò lãng mạn:",
            suggestions = listOf(suggestion),
            followUpPrompts = listOf("Gợi ý thêm hoa"),
            modelUsed = "gemini-2.5-flash",
        )

        val response = controller.askAssistant("Gợi ý hẹn hò")
        assertNotNull(response)
        assertEquals(2, controller.chatMessages.value.size) // 1 user + 1 model
        assertEquals("user", controller.chatMessages.value[0].role)
        assertEquals("model", controller.chatMessages.value[1].role)

        // 1-tap save suggestion
        assertFalse(controller.isSuggestionSaved("sug_romantic_dinner"))
        val savedOk = controller.saveSuggestionToCatalog(suggestion)
        assertTrue(savedOk)
        assertTrue(controller.isSuggestionSaved("sug_romantic_dinner"))
        assertEquals(1, savedItems.size)
        assertEquals("sug_romantic_dinner", savedItems.first().suggestionId)
    }
}
