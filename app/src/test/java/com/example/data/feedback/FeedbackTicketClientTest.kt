package com.example.data.feedback

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FeedbackTicketClientTest {

    @Test
    fun submitTicket_validatesMessageAndEmailBeforeNetworkCall() = runBlocking {
        var called = false
        val client = FeedbackTicketClient(
            baseUrlProvider = { "https://api.example.com" },
            httpClient = OkHttpClient.Builder().addInterceptor { chain ->
                called = true
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(201)
                    .message("Created")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }.build(),
        )

        val shortOutcome = client.submitTicket(FeedbackTicketRequest(message = "abc"))
        assertTrue(shortOutcome is FeedbackSubmitOutcome.ValidationError)
        assertFalse(called)

        val badEmailOutcome = client.submitTicket(
            FeedbackTicketRequest(message = "App crashes when opening calendar", email = "not-an-email")
        )
        assertTrue(badEmailOutcome is FeedbackSubmitOutcome.ValidationError)
        assertFalse(called)
    }

    @Test
    fun submitTicket_sendsContractHeadersAndPayloadAndParsesReceipt() = runBlocking {
        var capturedAppId: String? = null
        var capturedIdempotencyHeader: String? = null
        var capturedAuth: String? = null
        var capturedBodyJson: JSONObject? = null

        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            capturedAppId = req.header("x-app-id")
            capturedIdempotencyHeader = req.header("Idempotency-Key")
            capturedAuth = req.header("Authorization")
            val buffer = Buffer()
            req.body?.writeTo(buffer)
            capturedBodyJson = JSONObject(buffer.readUtf8())
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(201)
                .message("Created")
                .body(
                    """{"ok":true,"id":"fb-1","ticketCode":"TKT-9A2B3C","status":"open","deduplicated":false}"""
                        .toResponseBody("application/json".toMediaType())
                )
                .build()
        }.build()

        val client = FeedbackTicketClient(
            baseUrlProvider = { "https://api.example.com" },
            accessTokenProvider = { "jwt-token-123" },
            deviceHashProvider = { "device-hash-0001" },
            allowDebugHttp = false,
            clock = { 1_730_000_000_000L },
            httpClient = http,
        )

        val outcome = client.submitTicket(
            FeedbackTicketRequest(
                category = FeedbackCategory.BILLING,
                severity = FeedbackSeverity.HIGH,
                subject = "Pro restore pending",
                message = "Purchased yearly Pro and need restore check",
                email = "couple@example.com",
                supportCode = "SUP-1234",
                appVersion = "1.1.0",
                osVersion = "Android 14",
                deviceModel = "Pixel 8",
                screenName = "SettingsScreen",
                diagnostics = mapOf("isVip" to "false", "isOnline" to "true"),
                idempotencyKey = "inlove-test-key-001",
            )
        )

        assertTrue(outcome is FeedbackSubmitOutcome.Success)
        val receipt = (outcome as FeedbackSubmitOutcome.Success).receipt
        assertEquals("TKT-9A2B3C", receipt.ticketCode)
        assertEquals("open", receipt.status)
        assertFalse(receipt.deduplicated)
        assertEquals("inlove", capturedAppId)
        assertEquals("inlove-test-key-001", capturedIdempotencyHeader)
        assertEquals("Bearer jwt-token-123", capturedAuth)
        assertEquals("billing", capturedBodyJson?.optString("category"))
        assertEquals("high", capturedBodyJson?.optString("severity"))
        assertEquals("android", capturedBodyJson?.optString("platform"))
        assertEquals("inlove-test-key-001", capturedBodyJson?.optString("idempotencyKey"))
    }

    @Test
    fun submitTicket_handlesOfflineIoExceptionCleanly() = runBlocking {
        val http = OkHttpClient.Builder().addInterceptor {
            throw IOException("offline")
        }.build()
        val client = FeedbackTicketClient(
            baseUrlProvider = { "https://api.example.com" },
            httpClient = http,
        )
        val outcome = client.submitTicket(
            FeedbackTicketRequest(message = "Offline network error test message")
        )
        assertTrue(outcome is FeedbackSubmitOutcome.Error)
        assertTrue((outcome as FeedbackSubmitOutcome.Error).retryable)
    }

    @Test
    fun lookupTicket_validatesFormatAndParsesNonPiiStatus() = runBlocking {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            assertEquals("inlove", req.header("x-app-id"))
            val code = req.url.queryParameter("ticketCode")
            if (code == "TKT-404404") {
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(404)
                    .message("Not Found")
                    .body("""{"error":"TICKET_NOT_FOUND"}""".toResponseBody("application/json".toMediaType()))
                    .build()
            } else {
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        """{"ticketCode":"$code","category":"bug","severity":"high","status":"in_progress","createdAt":"2026-12-16T00:00:00Z","updatedAt":"2026-12-16T01:00:00Z","hasAdminResponse":true,"publicReply":"Fixed in v2.5.1, please update."}"""
                            .toResponseBody("application/json".toMediaType()))
                    .build()
            }
        }.build()

        val client = FeedbackTicketClient(
            baseUrlProvider = { "https://api.example.com" },
            httpClient = http,
        )

        assertTrue(client.lookupTicket("bad-code") is FeedbackLookupOutcome.InvalidCode)
        assertTrue(client.lookupTicket("TKT-404404") is FeedbackLookupOutcome.NotFound)
        val found = client.lookupTicket("tkt-ab12cd")
        assertTrue(found is FeedbackLookupOutcome.Success)
        val status = (found as FeedbackLookupOutcome.Success).status
        assertEquals("TKT-AB12CD", status.ticketCode)
        assertEquals("in_progress", status.status)
        assertTrue(status.hasAdminResponse)
        assertEquals("Fixed in v2.5.1, please update.", status.publicReply)
    }

    @Test
    fun receiptStore_persistsAndUpdatesTicketStatus() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences("test_feedback_receipts", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        val store = FeedbackReceiptStore(prefs)

        store.save(
            FeedbackTicketReceipt(
                id = "id-1",
                ticketCode = "TKT-111222",
                status = "open",
                deduplicated = false,
                category = FeedbackCategory.BUG,
                severity = FeedbackSeverity.MEDIUM,
                subject = "Test bug",
                createdAtMs = 100L,
            )
        )
        val updated = store.updateStatus("TKT-111222", "resolved")
        assertEquals(1, updated.size)
        assertEquals("resolved", updated.first().status)
    }

    @Test
    fun checkHealth_sendsInloveAppIdAndMapsConnectedOfflineUnconfigured() = runBlocking {
        var capturedAppId: String? = null
        var capturedUrl: String? = null
        val okHttp = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            capturedAppId = req.header("x-app-id")
            capturedUrl = req.url.toString()
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body("""{"ok":true,"appId":"inlove","status":"ok"}""".toResponseBody("application/json".toMediaType()))
                .build()
        }.build()

        val connected = FeedbackTicketClient(
            baseUrlProvider = { "http://10.0.2.2:8787" },
            allowDebugHttp = true,
            httpClient = okHttp,
        ).checkHealth()
        assertTrue(connected is BackendHealthOutcome.Connected)
        assertEquals("inlove", capturedAppId)
        assertEquals("http://10.0.2.2:8787/api/v1/health", capturedUrl)

        val unconfigured = FeedbackTicketClient(baseUrlProvider = { "" }).checkHealth()
        assertTrue(unconfigured is BackendHealthOutcome.Unconfigured)

        val offlineHttp = OkHttpClient.Builder().addInterceptor { throw IOException("down") }.build()
        val offline = FeedbackTicketClient(
            baseUrlProvider = { "http://10.0.2.2:8787" },
            allowDebugHttp = true,
            httpClient = offlineHttp,
        ).checkHealth()
        assertTrue(offline is BackendHealthOutcome.Offline)
    }
}
