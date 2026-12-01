package com.example.shared.ai

import com.example.shared.ai.fakes.FakeDirectGeminiGateway
import com.example.shared.catalog.ItemSourceOrigin
import com.example.shared.dossier.PartnerDossier
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GeminiRestWireCodecTest {

    @Test
    fun endpointUrl_isSanitized() {
        val url = GeminiRestWireCodec.buildEndpointUrl("gemini-2.5-flash")
        assertEquals("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent", url)

        val badUrl = GeminiRestWireCodec.buildEndpointUrl("model/with/bad/chars!@#")
        assertEquals("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent", badUrl)
    }

    @Test
    fun testConnectionBody_encodesValidJson() {
        val body = GeminiRestWireCodec.buildTestConnectionRequestBody()
        assertTrue(body.contains("\"contents\""))
        assertTrue(body.contains("\"maxOutputTokens\""))
    }

    @Test
    fun giftAdviceRequestBody_containsUserPromptAndSchema() {
        val request = AiGiftRequest(
            dossier = PartnerDossier(nickname = "Em Yêu"),
            occasionId = "occ_anniv",
            occasionTitle = "Kỷ niệm 1 năm",
        )
        val body = GeminiRestWireCodec.buildGiftAdviceRequestBody(request)
        assertTrue(body.contains("Kỷ niệm 1 năm"))
        assertTrue(body.contains("responseMimeType"))
        assertTrue(body.contains("application/json"))
    }

    @Test
    fun extractCandidateText_handlesRawAndMarkdownFences() {
        val rawJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "text": "```json\n{\"answerMarkdown\": \"Hello Romance!\"}\n```" }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val extracted = GeminiRestWireCodec.extractCandidateText(rawJson)
        assertNotNull(extracted)
        assertEquals("{\"answerMarkdown\": \"Hello Romance!\"}", extracted)
    }

    @Test
    fun parseInteractiveQaResponse_mapsDiverseSuggestionsWithAiSavedOrigin() {
        val rawGeminiResponse = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\n  \"answerMarkdown\": \"Lịch trình hẹn hò tuyệt vời!\",\n  \"followUpPrompts\": [\"Quán ăn tiếp theo?\"],\n  \"suggestions\": [\n    {\n      \"type\": \"GIFT_COMBO\",\n      \"titleVi\": \"Bó hoa tulip kèm thiệp\",\n      \"titleEn\": \"Tulip bouquet with card\",\n      \"budgetTier\": \"MID_300K_800K\"\n    },\n    {\n      \"type\": \"COUPLE_ITEM\",\n      \"titleVi\": \"Vòng tay bạc đôi\",\n      \"titleEn\": \"Matching silver bracelets\",\n      \"subtlety\": \"SUBTLE_EVERYDAY\"\n    },\n    {\n      \"type\": \"DINING_SPOT\",\n      \"titleVi\": \"Quán nướng Hàn Quốc\",\n      \"titleEn\": \"Korean BBQ\",\n      \"signatureDishes\": [\"Ba chỉ bò\", \"Canh kim chi\"]\n    },\n    {\n      \"type\": \"OUTING_TREND\",\n      \"titleVi\": \"Workshop làm gốm đôi\",\n      \"titleEn\": \"Couples Pottery Workshop\",\n      \"stepByStepPlan\": [\"Đến studio\", \"Nhào đất cùng nhau\"]\n    }\n  ]\n}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = GeminiRestWireCodec.parseInteractiveQaResponse(
            rawResponseJson = rawGeminiResponse,
            modelId = "gemini-2.5-flash",
            nowEpochMs = 1700000000000L,
        )

        assertNotNull(parsed)
        assertEquals("Lịch trình hẹn hò tuyệt vời!", parsed.answerMarkdown)
        assertEquals(4, parsed.suggestions.size)

        val giftCombo = parsed.suggestions[0].giftCombo
        assertNotNull(giftCombo)
        assertEquals(ItemSourceOrigin.USER_AI_SAVED, giftCombo.origin)
        assertEquals("Bó hoa tulip kèm thiệp", giftCombo.title.vi)

        val coupleItem = parsed.suggestions[1].coupleItem
        assertNotNull(coupleItem)
        assertEquals(ItemSourceOrigin.USER_AI_SAVED, coupleItem.origin)
        assertEquals("Vòng tay bạc đôi", coupleItem.title.vi)

        val diningSpot = parsed.suggestions[2].diningSpot
        assertNotNull(diningSpot)
        assertEquals(ItemSourceOrigin.USER_AI_SAVED, diningSpot.origin)
        assertEquals(2, diningSpot.signatureDishes.size)

        val outingTrend = parsed.suggestions[3].outingTrend
        assertNotNull(outingTrend)
        assertEquals(ItemSourceOrigin.USER_AI_SAVED, outingTrend.origin)
        assertEquals(2, outingTrend.stepByStepPlan.size)
    }

    @Test
    fun mapHttpError_returnsAccurateErrorCodes() {
        val r400 = GeminiRestWireCodec.mapHttpError(400, false)
        assertEquals(ByokErrorCode.PARSE_ERROR, r400.errorCode)

        val r401 = GeminiRestWireCodec.mapHttpError(401, false)
        assertEquals(ByokErrorCode.INVALID_KEY_OR_PERMISSION, r401.errorCode)

        val r403 = GeminiRestWireCodec.mapHttpError(403, false)
        assertEquals(ByokErrorCode.INVALID_KEY_OR_PERMISSION, r403.errorCode)

        val r404 = GeminiRestWireCodec.mapHttpError(404, false)
        assertEquals(ByokErrorCode.MODEL_NOT_FOUND, r404.errorCode)

        val r429 = GeminiRestWireCodec.mapHttpError(429, false)
        assertEquals(ByokErrorCode.RATE_LIMITED, r429.errorCode)

        val r500 = GeminiRestWireCodec.mapHttpError(500, false)
        assertEquals(ByokErrorCode.NETWORK_ERROR, r500.errorCode)
    }

    @Test
    fun fakeDirectGeminiGateway_operatesCorrectly() = runTest {
        val gateway = FakeDirectGeminiGateway()

        val emptyRes = gateway.testConnection("", "gemini-2.5-flash")
        assertFalse(emptyRes.success)
        assertEquals(ByokErrorCode.EMPTY_KEY, emptyRes.errorCode)

        val okRes = gateway.testConnection("AIzaFakeKey12345678", "gemini-2.5-flash")
        assertTrue(okRes.success)

        val advice = gateway.generateGiftAdvice(
            apiKey = "AIzaFakeKey12345678",
            modelId = "gemini-2.5-flash",
            request = AiGiftRequest(
                dossier = PartnerDossier(),
                occasionId = "occ_1",
                occasionTitle = "Sinh nhật",
            ),
        )
        assertEquals(AdviceSource.BYOK_DIRECT_GEMINI, advice.source)
        assertFalse(advice.usedFreeAllowance)
    }
}
