package com.example.ui.screens.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.feedback.FeedbackCategory
import com.example.data.feedback.FeedbackSeverity
import com.example.data.feedback.FeedbackTicketClient
import com.example.data.feedback.FeedbackTicketReceipt
import com.example.ui.theme.MyApplicationTheme
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class SupportTicketSheetTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun submitTicket_showsValidationErrorForShortMessage_thenShowsReceiptOnSuccess() {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(201)
                .message("Created")
                .body(
                    """{"ok":true,"id":"id-1","ticketCode":"TKT-8899AA","status":"open","deduplicated":false}"""
                        .toResponseBody("application/json".toMediaType())
                )
                .build()
        }.build()

        val client = FeedbackTicketClient(
            baseUrlProvider = { "https://api.example.com" },
            httpClient = http,
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                SupportTicketSheet(
                    isEnglish = true,
                    clientOverride = client,
                    onDismiss = {},
                )
            }
        }

        // Short message triggers inline validation error
        composeTestRule.onNodeWithTag("input_ticket_message").performScrollTo().performTextInput("hi")
        composeTestRule.onNodeWithTag("btn_submit_ticket").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("ticket_submit_error").performScrollTo().assertIsDisplayed()

        // Valid message submits and displays ticketCode receipt
        composeTestRule.onNodeWithTag("input_ticket_message").performScrollTo().performTextInput(" there, alarm did not ring")
        composeTestRule.onNodeWithTag("btn_submit_ticket").performScrollTo().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("ticket_receipt_card").assertExists()
                true
            }.getOrDefault(false)
        }

        composeTestRule.onNodeWithTag("ticket_receipt_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("ticket_receipt_code").performScrollTo().assertIsDisplayed().assertTextEquals("TKT-8899AA")
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("support_backend_status_pill").assertTextContains("Backend connected")
                true
            }.getOrDefault(false)
        }
    }

    @Test
    fun backendStatusPill_showsOfflineAndRetriesOnTap() {
        var healthy = false
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            if (!healthy) throw java.io.IOException("offline")
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body("""{"ok":true,"appId":"inlove","status":"ok"}""".toResponseBody("application/json".toMediaType()))
                .build()
        }.build()

        val client = FeedbackTicketClient(
            baseUrlProvider = { "http://10.0.2.2:8787" },
            allowDebugHttp = true,
            httpClient = http,
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                SupportTicketSheet(isEnglish = true, clientOverride = client, onDismiss = {})
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("support_backend_status_pill").assertTextContains("Backend offline")
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("support_backend_status_pill").assertTextContains("Backend offline")

        healthy = true
        composeTestRule.onNodeWithTag("btn_retry_backend_health").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("support_backend_status_pill").assertTextContains("Backend connected")
                true
            }.getOrDefault(false)
        }
    }

    @Test
    fun lookupTicket_prefillsLatestReceiptAndRendersPublicReply() {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            if (req.url.encodedPath.endsWith("/health")) {
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("""{"ok":true,"appId":"inlove","status":"ok"}""".toResponseBody("application/json".toMediaType()))
                    .build()
            } else {
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        """{"ticketCode":"TKT-PRE777","category":"bug","severity":"medium","status":"resolved","createdAt":"2026-12-16T00:00:00Z","updatedAt":"2026-12-16T08:00:00Z","hasAdminResponse":true,"publicReply":"Patched reminder sync in build 2.5."}"""
                            .toResponseBody("application/json".toMediaType())
                    )
                    .build()
            }
        }.build()

        val client = FeedbackTicketClient(
            baseUrlProvider = { "https://api.example.com" },
            httpClient = http,
        )
        val initial = listOf(
            FeedbackTicketReceipt(
                id = "id-pre",
                ticketCode = "TKT-PRE777",
                status = "open",
                deduplicated = false,
                category = FeedbackCategory.BUG,
                severity = FeedbackSeverity.MEDIUM,
                subject = "Sync question",
                createdAtMs = 1L,
            )
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                SupportTicketSheet(
                    isEnglish = true,
                    initialReceipts = initial,
                    clientOverride = client,
                    onDismiss = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("input_ticket_lookup").performScrollTo().assertTextContains("TKT-PRE777")
        composeTestRule.onNodeWithTag("btn_lookup_ticket").performScrollTo().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            runCatching {
                composeTestRule.onNodeWithTag("ticket_lookup_reply").assertExists()
                true
            }.getOrDefault(false)
        }
        composeTestRule.onNodeWithTag("ticket_lookup_reply").performScrollTo().assertIsDisplayed()
            .assertTextContains("Patched reminder sync in build 2.5.", substring = true)
    }
}
