package com.example.data.feedback

import com.example.BuildConfig
import com.example.data.remotesync.VercelRemoteSyncGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * HTTPS client for `app-backend` structured support tickets (`POST /api/v1/feedback` and
 * `GET /api/v1/feedback?ticketCode=...`). Always attaches `x-app-id: inlove`.
 */
class FeedbackTicketClient(
    private val baseUrlProvider: () -> String = { VercelRemoteSyncGateway.defaultRuntimeBaseUrl() },
    private val accessTokenProvider: suspend () -> String? = { null },
    private val deviceHashProvider: () -> String? = { null },
    private val appCheckTokenProvider: suspend () -> String? = { null },
    private val allowDebugHttp: Boolean = BuildConfig.DEBUG,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val httpClient: OkHttpClient = defaultClient(),
) {
    fun isConfigured(): Boolean = validatedBaseUrl() != null

    suspend fun checkHealth(): BackendHealthOutcome = withContext(Dispatchers.IO) {
        val baseUrl = validatedBaseUrl() ?: return@withContext BackendHealthOutcome.Unconfigured
        val req = baseRequestBuilder("$baseUrl/api/v1/health").get().build()
        runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext BackendHealthOutcome.Offline(
                        reasonVi = "Máy chủ phản hồi HTTP ${resp.code}",
                        reasonEn = "Backend returned HTTP ${resp.code}",
                    )
                }
                val raw = resp.body?.string().orEmpty()
                val obj = runCatching { JSONObject(raw) }.getOrNull()
                BackendHealthOutcome.Connected(
                    appId = obj?.optString("appId").orEmpty().ifBlank { VercelRemoteSyncGateway.APP_ID_INLOVE },
                    status = obj?.optString("status").orEmpty().ifBlank { "ok" },
                )
            }
        }.getOrElse {
            BackendHealthOutcome.Offline(
                reasonVi = "Không kết nối được máy chủ cục bộ/từ xa.",
                reasonEn = "Unable to reach support backend.",
            )
        }
    }

    suspend fun submitTicket(request: FeedbackTicketRequest): FeedbackSubmitOutcome =
        withContext(Dispatchers.IO) {
            request.validate()?.let { (vi, en) ->
                return@withContext FeedbackSubmitOutcome.ValidationError(vi, en)
            }
            val baseUrl = validatedBaseUrl() ?: return@withContext FeedbackSubmitOutcome.Unconfigured
            val payload = request.toJson()
            val idempotencyKey = payload.optString("idempotencyKey")
            val reqBuilder = baseRequestBuilder("$baseUrl/api/v1/feedback")
                .header("Idempotency-Key", idempotencyKey)
                .post(payload.toString().toRequestBody(JSON_MEDIA))
            attachOptionalAuth(reqBuilder)

            runCatching {
                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    val obj = runCatching { JSONObject(raw) }.getOrNull()
                    if (resp.isSuccessful && obj != null && obj.optBoolean("ok", false)) {
                        val ticketCode = obj.optString("ticketCode")
                        if (ticketCode.isBlank()) {
                            return@withContext FeedbackSubmitOutcome.Error(
                                code = "INVALID_RESPONSE",
                                messageVi = "Phản hồi máy chủ chưa có mã phiếu.",
                                messageEn = "Server response is missing a ticket code.",
                                retryable = true,
                            )
                        }
                        return@withContext FeedbackSubmitOutcome.Success(
                            FeedbackTicketReceipt(
                                id = obj.optString("id"),
                                ticketCode = ticketCode,
                                status = obj.optString("status", "open"),
                                deduplicated = obj.optBoolean("deduplicated", false),
                                category = request.category,
                                severity = request.severity,
                                subject = request.subject.trim(),
                                createdAtMs = clock(),
                            )
                        )
                    }
                    mapSubmitHttpError(resp.code, obj)
                }
            }.getOrElse {
                FeedbackSubmitOutcome.Error(
                    code = "NETWORK_ERROR",
                    messageVi = "Không thể kết nối máy chủ. Phiếu của bạn chưa mất — hãy thử gửi lại.",
                    messageEn = "Connection unavailable. Your message is preserved — tap Retry.",
                    retryable = true,
                )
            }
        }

    suspend fun lookupTicket(rawTicketCode: String): FeedbackLookupOutcome =
        withContext(Dispatchers.IO) {
            val cleanCode = rawTicketCode.trim().uppercase()
            if (!FeedbackTicketRequest.TICKET_CODE_REGEX.matches(cleanCode)) {
                return@withContext FeedbackLookupOutcome.InvalidCode
            }
            val baseUrl = validatedBaseUrl() ?: return@withContext FeedbackLookupOutcome.Unconfigured
            val encoded = URLEncoder.encode(cleanCode, "UTF-8")
            val reqBuilder = baseRequestBuilder("$baseUrl/api/v1/feedback?ticketCode=$encoded").get()
            attachOptionalAuth(reqBuilder)

            runCatching {
                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    val obj = runCatching { JSONObject(raw) }.getOrNull()
                    when {
                        resp.isSuccessful && obj != null -> {
                            val ticketCode = obj.optString("ticketCode", cleanCode)
                            val publicReply = obj.optString("publicReply").ifBlank { obj.optString("public_reply") }.trim()
                            FeedbackLookupOutcome.Success(
                                FeedbackTicketStatus(
                                    ticketCode = ticketCode,
                                    category = obj.optString("category", "bug"),
                                    severity = obj.optString("severity", "medium"),
                                    status = obj.optString("status", "open"),
                                    createdAt = obj.optString("createdAt"),
                                    updatedAt = obj.optString("updatedAt"),
                                    hasAdminResponse = obj.optBoolean("hasAdminResponse", publicReply.isNotEmpty()),
                                    publicReply = publicReply,
                                )
                            )
                        }
                        resp.code == 400 -> FeedbackLookupOutcome.InvalidCode
                        resp.code == 404 -> FeedbackLookupOutcome.NotFound
                        resp.code == 429 -> FeedbackLookupOutcome.Error(
                            code = "RATE_LIMITED",
                            messageVi = "Bạn tra cứu quá nhanh, vui lòng thử lại sau ít phút.",
                            messageEn = "Too many lookups. Please try again in a moment.",
                            retryable = true,
                        )
                        else -> FeedbackLookupOutcome.Error(
                            code = obj?.optString("error").orEmpty().ifBlank { "HTTP_${resp.code}" },
                            messageVi = "Không thể kiểm tra trạng thái phiếu lúc này.",
                            messageEn = "Unable to check ticket status right now.",
                            retryable = resp.code >= 500,
                        )
                    }
                }
            }.getOrElse {
                FeedbackLookupOutcome.Error(
                    code = "NETWORK_ERROR",
                    messageVi = "Không có kết nối mạng để tra cứu trạng thái.",
                    messageEn = "Offline — unable to refresh ticket status.",
                    retryable = true,
                )
            }
        }

    private fun mapSubmitHttpError(statusCode: Int, obj: JSONObject?): FeedbackSubmitOutcome.Error {
        val code = obj?.optString("error").orEmpty().ifBlank { "HTTP_$statusCode" }
        return when (statusCode) {
            429 -> FeedbackSubmitOutcome.Error(
                code = "RATE_LIMITED",
                messageVi = "Bạn vừa gửi nhiều yêu cầu liên tiếp. Vui lòng thử lại sau ít phút.",
                messageEn = "Too many submissions right now. Please try again shortly.",
                retryable = true,
            )
            in 400..499 -> FeedbackSubmitOutcome.Error(
                code = code,
                messageVi = "Thông tin gửi chưa hợp lệ ($code). Vui lòng kiểm tra lại.",
                messageEn = "Please review your ticket fields ($code).",
                retryable = false,
            )
            else -> FeedbackSubmitOutcome.Error(
                code = code,
                messageVi = "Máy chủ đang bận. Vui lòng nhấn Thử lại.",
                messageEn = "Service is temporarily busy. Please tap Retry.",
                retryable = true,
            )
        }
    }

    private fun baseRequestBuilder(url: String): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header(VercelRemoteSyncGateway.HEADER_APP_ID, VercelRemoteSyncGateway.APP_ID_INLOVE)
        deviceHashProvider()?.trim()?.takeIf { it.length in 8..128 }?.let {
            builder.header(VercelRemoteSyncGateway.HEADER_DEVICE_HASH, it)
        }
        return builder
    }

    private suspend fun attachOptionalAuth(builder: Request.Builder) {
        runCatching { accessTokenProvider() }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }?.let {
            builder.header("Authorization", "Bearer $it")
        }
        runCatching { appCheckTokenProvider() }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }?.let {
            builder.header("X-Firebase-AppCheck", it)
        }
    }

    private fun validatedBaseUrl(): String? =
        VercelRemoteSyncGateway.validateBackendBaseUrl(baseUrlProvider(), allowDebugHttp)

    companion object {
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }
}
