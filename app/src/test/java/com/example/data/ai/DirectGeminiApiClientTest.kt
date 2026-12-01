package com.example.data.ai

import com.example.shared.ai.AdviceSource
import com.example.shared.ai.AiGiftRequest
import com.example.shared.ai.ByokErrorCode
import com.example.shared.ai.GeminiQaRequest
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.IOException

class DirectGeminiApiClientTest {

    private val capturedRequests = mutableListOf<Request>()
    private var mockResponseCode = 200
    private var mockResponseBody = ""
    private var mockException: IOException? = null

    private lateinit var client: DirectGeminiApiClient

    @Before
    fun setUp() {
        capturedRequests.clear()
        mockResponseCode = 200
        mockResponseBody = ""
        mockException = null

        val mockInterceptor = Interceptor { chain ->
            val request = chain.request()
            capturedRequests.add(request)

            mockException?.let { throw it }

            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(mockResponseCode)
                .message(if (mockResponseCode == 200) "OK" else "Error")
                .body(mockResponseBody.toResponseBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }

        val testOkHttpClient = OkHttpClient.Builder()
            .addInterceptor(mockInterceptor)
            .build()

        client = DirectGeminiApiClient(
            httpClient = testOkHttpClient,
            clock = { 1_700_000_000_000L },
        )
    }

    @Test
    fun testConnectionWithEmptyKeyReturnsEmptyKeyError() = runBlocking {
        val result = client.testConnection("   ", "gemini-2.5-flash")

        assertFalse(result.success)
        assertEquals(ByokErrorCode.EMPTY_KEY, result.errorCode)
        assertTrue(capturedRequests.isEmpty())
    }

    @Test
    fun testConnectionSuccessfulSendsHeaderAndChecksUrlSecurity() = runBlocking {
        mockResponseCode = 200
        mockResponseBody = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "text": "{ \"status\": \"pong\" }" }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val rawKey = "AIzaSyD-testKey123"
        val result = client.testConnection(rawKey, "gemini-2.5-flash")

        assertTrue(result.success)
        assertEquals("gemini-2.5-flash", result.modelId)
        assertEquals(1, capturedRequests.size)

        val request = capturedRequests[0]
        assertEquals("POST", request.method)
        assertEquals(rawKey, request.header("x-goog-api-key"))

        val urlString = request.url.toString()
        assertTrue(urlString.startsWith("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
        // Strict Security Invariant: API Key MUST NOT appear in URL query string
        assertFalse(urlString.contains("key="))
        assertFalse(urlString.contains("apiKey="))
    }

    @Test
    fun testConnectionHttp403MapsToInvalidKeyError() = runBlocking {
        mockResponseCode = 403
        mockResponseBody = """{ "error": { "code": 403, "message": "API_KEY_INVALID" } }"""

        val result = client.testConnection("AIzaSyD-badKey", "gemini-2.5-flash")

        assertFalse(result.success)
        assertEquals(ByokErrorCode.INVALID_KEY_OR_PERMISSION, result.errorCode)
    }

    @Test
    fun testConnectionNetworkErrorReturnsNetworkErrorResult() = runBlocking {
        mockException = IOException("Connection reset by peer")

        val result = client.testConnection("AIzaSyD-anyKey", "gemini-2.5-flash")

        assertFalse(result.success)
        assertEquals(ByokErrorCode.NETWORK_ERROR, result.errorCode)
        assertTrue(result.messageEn.contains("Connection reset by peer"))
    }

    @Test
    fun generateGiftAdviceParsesCandidatesWithByokSource() = runBlocking {
        mockResponseCode = 200
        mockResponseBody = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\n  \"summaryHeadline\": \"Gợi ý quà lãng mạn\",\n  \"recommendations\": [\n    {\n      \"id\": \"byok_rec_1\",\n      \"title\": \"Vòng tay bạc khắc tên\",\n      \"category\": \"Trang sức\",\n      \"priceRangeLabel\": \"400k - 600k\",\n      \"estimatedMinVnd\": 400000,\n      \"estimatedMaxVnd\": 600000,\n      \"matchScore\": 95,\n      \"reason\": \"Kỷ niệm ngày yêu\",\n      \"preparationPlan\": \"Đặt khắc trước 3 ngày\",\n      \"matchedInterests\": [\"fashion\"],\n      \"leadTimeDays\": 3\n    }\n  ],\n  \"loveNotes\": [],\n  \"tabooWarnings\": [],\n  \"prepTimeline\": [\"Ngày 1: Đặt vòng\", \"Ngày 3: Nhận hàng\"]\n}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val req = AiGiftRequest(
            dossier = com.example.shared.dossier.PartnerDossier(),
            occasionId = "anniversary",
            occasionTitle = "Kỷ niệm 1 năm",
        )

        val bundle = client.generateGiftAdvice("AIzaSyD-validKey", "gemini-2.5-flash", req)

        assertEquals(AdviceSource.BYOK_DIRECT_GEMINI, bundle.source)
        assertEquals("Gợi ý quà lãng mạn", bundle.summaryHeadline)
        assertEquals(1, bundle.recommendations.size)
        assertEquals("Vòng tay bạc khắc tên", bundle.recommendations[0].title)
        assertFalse(bundle.usedFreeAllowance)
        assertEquals(null, bundle.remainingFreeAllowance)
    }

    @Test
    fun askLoveAssistantParsesStructuredSuggestions() = runBlocking {
        mockResponseCode = 200
        mockResponseBody = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\n  \"answerMarkdown\": \"Gợi ý combo hoa tulip tinh tế cho bạn:\",\n  \"followUpPrompts\": [\"Cách chăm hoa tươi lâu\"],\n  \"suggestions\": [\n    {\n      \"type\": \"GIFT_COMBO\",\n      \"titleVi\": \"Bó hoa tulip trắng kèm thiệp viết tay\",\n      \"titleEn\": \"White tulip bouquet with handwritten card\",\n      \"subtitleVi\": \"Tinh tế & chân thành\",\n      \"subtitleEn\": \"Delicate and heartfelt\",\n      \"descriptionVi\": \"Phù hợp dịp kỷ niệm\",\n      \"descriptionEn\": \"Great for anniversary\",\n      \"budgetTier\": \"MID_300K_800K\",\n      \"minVnd\": 400000,\n      \"maxVnd\": 550000\n    }\n  ]\n}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val req = GeminiQaRequest(question = "Tặng hoa gì cho bạn nữ kỷ niệm 100 ngày?")
        val response = client.askLoveAssistant("AIzaSyD-validKey", "gemini-2.5-flash", req)

        assertTrue(response.answerMarkdown.contains("Gợi ý combo hoa tulip"))
        assertEquals(1, response.followUpPrompts.size)
        assertEquals("Cách chăm hoa tươi lâu", response.followUpPrompts[0])
        assertEquals(1, response.suggestions.size)
        val suggestion = response.suggestions[0]
        assertNotNull(suggestion.giftCombo)
        assertEquals("Bó hoa tulip trắng kèm thiệp viết tay", suggestion.giftCombo?.title?.vi)
    }
}
