package com.example.data.remotesync

import com.example.BuildConfig
import com.example.shared.sync.DeviceRegistrationPayload
import com.example.shared.sync.PendingServerMutation
import com.example.shared.sync.RemoteBootstrapResult
import com.example.shared.sync.RemoteGiftAiCapability
import com.example.shared.sync.RemoteSyncGateway
import com.example.shared.sync.RemoteSyncJson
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
 * HTTPS client communicating with the standalone app-backend Worker.
 * Always includes `x-app-id: inlove` (and optional `x-device-hash`) on every call.
 * Silently returns [RemoteBootstrapResult.Unconfigured] when `INLOVE_API_BASE_URL` is blank.
 */
class VercelRemoteSyncGateway(
    private val baseUrlProvider: () -> String,
    private val idTokenProvider: suspend () -> String?,
    private val appCheckTokenProvider: suspend () -> String? = { null },
    private val deviceHashProvider: () -> String? = { null },
    private val allowDebugHttp: Boolean = BuildConfig.DEBUG,
    private val httpClient: OkHttpClient = defaultClient(),
) : RemoteSyncGateway {

    override suspend fun fetchBootstrap(
        countryCode: String,
        locale: String,
        ifNoneMatch: String?,
    ): RemoteBootstrapResult = withContext(Dispatchers.IO) {
        val baseUrl = validatedBaseUrl() ?: return@withContext RemoteBootstrapResult.Unconfigured
        val url = "$baseUrl/api/v1/sync/bootstrap?country=${countryCode.uppercase()}&locale=$locale"
        val reqBuilder = baseRequestBuilder(url).get()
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

    override suspend fun fetchGiftAiStatus(): RemoteGiftAiCapability? = withContext(Dispatchers.IO) {
        val baseUrl = validatedBaseUrl() ?: return@withContext null
        val reqBuilder = baseRequestBuilder("$baseUrl/api/v1/ai/status").get()
        attachAuthHeaders(reqBuilder)
        runCatching {
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body?.string() ?: return@withContext null
                val obj = JSONObject(body)
                val limits = obj.optJSONObject("limits")
                RemoteGiftAiCapability(
                    serverEnabled = obj.optBoolean("serverEnabled", false),
                    hasServerKey = obj.optBoolean("hasServerKey", obj.optBoolean("serverEnabled", false)),
                    allowByokFallback = obj.optBoolean("allowByokFallback", true),
                    model = obj.optString("model", "gemini-2.5-flash").ifBlank { "gemini-2.5-flash" },
                    freeDailyLimit = limits?.optInt("dailyFree", 3) ?: 3,
                    vipDailyLimit = limits?.optInt("dailyPro", 30) ?: 30,
                )
            }
        }.getOrNull()
    }

    override suspend fun registerDevice(payload: DeviceRegistrationPayload): Boolean = withContext(Dispatchers.IO) {
        val baseUrl = validatedBaseUrl() ?: return@withContext false
        val idToken = idTokenProvider() ?: return@withContext false
        val json = RemoteSyncJson.encodeDeviceRegistration(payload)
        val reqBuilder = baseRequestBuilder("$baseUrl/api/v1/device/register")
            .post(json.toRequestBody(JSON_MEDIA))
            .header("Authorization", "Bearer $idToken")
        appCheckTokenProvider()?.takeIf { it.isNotBlank() }?.let {
            reqBuilder.header("X-Firebase-AppCheck", it)
        }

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
            val reqBuilder = baseRequestBuilder("$baseUrl/api/v1/couple/sync")
                .post(body.toRequestBody(JSON_MEDIA))
                .header("Authorization", "Bearer $idToken")
            appCheckTokenProvider()?.takeIf { it.isNotBlank() }?.let {
                reqBuilder.header("X-Firebase-AppCheck", it)
            }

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
        val reqBuilder = baseRequestBuilder("$baseUrl/api/v1/telemetry/ad-event")
            .post(body.toRequestBody(JSON_MEDIA))
        attachAuthHeaders(reqBuilder)
        runCatching {
            httpClient.newCall(reqBuilder.build()).execute().use { it.isSuccessful }
        }.getOrDefault(false)
    }

    private fun baseRequestBuilder(url: String): Request.Builder {
        val builder = Request.Builder()
            .url(url)
            .header(HEADER_APP_ID, APP_ID_INLOVE)
        deviceHashProvider()?.trim()?.takeIf { it.length in 8..128 }?.let {
            builder.header(HEADER_DEVICE_HASH, it)
        }
        return builder
    }

    private suspend fun attachAuthHeaders(builder: Request.Builder) {
        idTokenProvider()?.takeIf { it.isNotBlank() }?.let {
            builder.header("Authorization", "Bearer $it")
        }
        appCheckTokenProvider()?.takeIf { it.isNotBlank() }?.let {
            builder.header("X-Firebase-AppCheck", it)
        }
    }

    internal fun validatedBaseUrl(): String? = validateBackendBaseUrl(baseUrlProvider(), allowDebugHttp)

    companion object {
        const val APP_ID_INLOVE = "inlove"
        const val HEADER_APP_ID = "x-app-id"
        const val HEADER_DEVICE_HASH = "x-device-hash"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private val LOCAL_DEBUG_HOSTS = setOf("10.0.2.2", "localhost", "127.0.0.1")

        /**
         * Returns [BuildConfig.INLOVE_API_BASE_URL] on real Android devices/emulators while keeping
         * Robolectric host unit tests offline and hermetic when no mock server URL is injected.
         */
        fun defaultRuntimeBaseUrl(): String =
            if ("robolectric".equals(android.os.Build.FINGERPRINT, ignoreCase = true)) {
                ""
            } else {
                BuildConfig.INLOVE_API_BASE_URL
            }

        fun validateBackendBaseUrl(rawUrl: String, allowDebugHttp: Boolean): String? {
            val raw = rawUrl.trim().trimEnd('/')
            if (raw.isBlank()) return null
            val uri = runCatching { URI(raw) }.getOrNull() ?: return null
            val host = uri.host?.lowercase() ?: return null
            if (uri.scheme.equals("https", ignoreCase = true)) return raw
            if (allowDebugHttp && uri.scheme.equals("http", ignoreCase = true) && host in LOCAL_DEBUG_HOSTS) {
                return raw
            }
            return null
        }

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }
}
