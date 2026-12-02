package com.example.data.remotesync

import com.example.shared.sync.DeviceRegistrationPayload
import com.example.shared.sync.PendingServerMutation
import com.example.shared.sync.PurchaseClaimOutcome
import com.example.shared.sync.PurchaseClaimPayload
import com.example.shared.sync.PurchaseClaimResult
import com.example.shared.sync.RemoteBootstrapResult
import com.example.shared.sync.RemoteSyncGateway
import com.example.shared.sync.RemoteSyncJson
import com.example.shared.sync.StorePurchase
import com.example.shared.sync.claimResultForStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * HTTPS client for app-backend (the shared server), sending `x-app-id: inlove` on every call.
 * Silently returns [RemoteBootstrapResult.Unconfigured] when `INLOVE_API_BASE_URL` is blank.
 */
class VercelRemoteSyncGateway(
    private val baseUrlProvider: () -> String,
    private val idTokenProvider: suspend () -> String?,
    private val appCheckTokenProvider: suspend () -> String? = { null },
    private val httpClient: OkHttpClient = defaultClient(),
) : RemoteSyncGateway {

    override suspend fun fetchBootstrap(
        countryCode: String,
        locale: String,
        ifNoneMatch: String?,
    ): RemoteBootstrapResult = withContext(Dispatchers.IO) {
        val baseUrl = validatedBaseUrl() ?: return@withContext RemoteBootstrapResult.Unconfigured
        val url = "$baseUrl/api/v1/sync/bootstrap?country=${countryCode.uppercase()}&locale=$locale"
        val reqBuilder = request(url).get()
        if (!ifNoneMatch.isNullOrBlank()) reqBuilder.header("If-None-Match", ifNoneMatch)
        attachAuthHeaders(reqBuilder)

        runCatching {
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.code == 304) return@withContext RemoteBootstrapResult.NotModified
                if (!resp.isSuccessful) {
                    return@withContext RemoteBootstrapResult.Failure("HTTP ${resp.code}")
                }
                val body = resp.body?.string() ?: return@withContext RemoteBootstrapResult.Failure("Empty body")
                val parsed = RemoteSyncJson.decodeBootstrapOrNull(body)
                    ?: return@withContext RemoteBootstrapResult.Failure("Malformed bootstrap JSON")
                RemoteBootstrapResult.Success(
                    payload = parsed,
                    rawJson = body,
                    etag = resp.header("ETag"),
                )
            }
        }.getOrElse { err ->
            RemoteBootstrapResult.Failure(err.message ?: "Network error")
        }
    }

    override suspend fun registerDevice(payload: DeviceRegistrationPayload): Boolean = withContext(Dispatchers.IO) {
        val baseUrl = validatedBaseUrl() ?: return@withContext false
        val idToken = idTokenProvider() ?: return@withContext false
        val json = RemoteSyncJson.encodeDeviceRegistration(payload)
        val reqBuilder = request("$baseUrl/api/v1/device/register")
            .post(json.toRequestBody(JSON_MEDIA))
            .header("Authorization", "Bearer $idToken")
        appCheckTokenProvider()?.let { reqBuilder.header("X-Firebase-AppCheck", it) }

        runCatching {
            httpClient.newCall(reqBuilder.build()).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    override suspend fun flushMutations(mutations: List<PendingServerMutation>): List<String> =
        withContext(Dispatchers.IO) {
            if (mutations.isEmpty()) return@withContext emptyList()
            val baseUrl = validatedBaseUrl() ?: return@withContext emptyList()
            val idToken = idTokenProvider() ?: return@withContext emptyList()

            val arr = JSONArray()
            mutations.forEach { m ->
                val obj = runCatching { JSONObject(m.payloadJson) }.getOrElse { JSONObject() }
                obj.put("mutationId", m.mutationId)
                obj.put("clientTimestampMs", m.createdAtMs)
                arr.put(obj)
            }
            val body = JSONObject().put("mutations", arr).toString()
            val reqBuilder = request("$baseUrl/api/v1/couple/sync")
                .post(body.toRequestBody(JSON_MEDIA))
                .header("Authorization", "Bearer $idToken")
            appCheckTokenProvider()?.let { reqBuilder.header("X-Firebase-AppCheck", it) }

            runCatching {
                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext emptyList()
                    val parsed = JSONObject(resp.body?.string() ?: "{}")
                    val acked = parsed.optJSONArray("ackedMutationIds") ?: return@withContext emptyList()
                    List(acked.length()) { idx -> acked.optString(idx) }.filter { it.isNotBlank() }
                }
            }.getOrDefault(emptyList())
        }

    override suspend fun reportAdEvent(
        platform: String,
        countryCode: String,
        adFormat: String,
        event: String,
    ): Boolean = withContext(Dispatchers.IO) {
        val baseUrl = validatedBaseUrl() ?: return@withContext false
        val body = JSONObject()
            .put("platform", platform)
            .put("countryCode", countryCode.uppercase())
            .put("adFormat", adFormat)
            .put("event", event)
            .toString()
        val reqBuilder = request("$baseUrl/api/v1/telemetry/ad-event")
            .post(body.toRequestBody(JSON_MEDIA))
        attachAuthHeaders(reqBuilder)
        runCatching {
            httpClient.newCall(reqBuilder.build()).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    override suspend fun claimPurchase(purchase: StorePurchase, deviceHash: String): PurchaseClaimOutcome =
        withContext(Dispatchers.IO) {
            val retry = PurchaseClaimOutcome(PurchaseClaimResult.RETRY)
            val baseUrl = validatedBaseUrl() ?: return@withContext retry
            val idToken = idTokenProvider()?.takeIf { it.isNotBlank() } ?: return@withContext retry
            val json = RemoteSyncJson.encodePurchaseClaim(
                PurchaseClaimPayload(
                    productId = purchase.productId,
                    purchaseToken = purchase.purchaseToken,
                    deviceHash = deviceHash,
                ),
            )
            val reqBuilder = request("$baseUrl/api/v1/entitlements/claim")
                .post(json.toRequestBody(JSON_MEDIA))
                .header("Authorization", "Bearer $idToken")
            appCheckTokenProvider()?.takeIf { it.isNotBlank() }?.let { reqBuilder.header("X-Firebase-AppCheck", it) }

            runCatching {
                httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    val result = claimResultForStatus(resp.code)
                    val ent = if (result == PurchaseClaimResult.CLAIMED) {
                        resp.body?.string()?.let { RemoteSyncJson.decodeEntitlementOrNull(it) }
                    } else null
                    PurchaseClaimOutcome(result, ent)
                }
            }.getOrDefault(retry)
        }

    private fun request(url: String): Request.Builder = Request.Builder().url(url).header("x-app-id", APP_ID)

    private suspend fun attachAuthHeaders(builder: Request.Builder) {
        idTokenProvider()?.takeIf { it.isNotBlank() }?.let {
            builder.header("Authorization", "Bearer $it")
        }
        appCheckTokenProvider()?.takeIf { it.isNotBlank() }?.let {
            builder.header("X-Firebase-AppCheck", it)
        }
    }

    private fun validatedBaseUrl(): String? {
        val raw = baseUrlProvider().trim().trimEnd('/')
        if (raw.isBlank()) return null
        val uri = runCatching { URI(raw) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) return null
        return raw
    }

    companion object {
        private const val APP_ID = "inlove"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }
}
