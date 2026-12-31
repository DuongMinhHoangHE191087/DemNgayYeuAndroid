package com.example.data.auth

import com.example.BuildConfig
import com.example.data.remotesync.VercelRemoteSyncGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class BackendRemoteProfile(
    val uid: String,
    val email: String?,
    val displayName: String,
    val coupleCode: String?,
    val coupleStartDate: String?,
)

sealed interface BackendAuthOutcome<out T> {
    data class Success<T>(val value: T) : BackendAuthOutcome<T>
    data class Error(val code: String, val messageVi: String, val messageEn: String, val httpStatus: Int) : BackendAuthOutcome<Nothing>
    data object Unconfigured : BackendAuthOutcome<Nothing>
}

/**
 * HTTPS REST client for app-backend SSO & profile endpoints (`/api/v1/auth/...`, `/api/v1/me`, `/api/v1/couple/code`).
 * Sends `x-app-id: inlove` and `x-device-hash` on every call. Never leaks tokens in exceptions or logs.
 */
class BackendAuthClient(
    private val baseUrlProvider: () -> String = { BuildConfig.INLOVE_API_BASE_URL },
    private val deviceHashProvider: () -> String? = { null },
    private val appCheckTokenProvider: suspend () -> String? = { null },
    private val allowDebugHttp: Boolean = BuildConfig.DEBUG,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val httpClient: OkHttpClient = defaultClient(),
) {
    fun isConfigured(): Boolean = validatedBaseUrl() != null

    suspend fun signup(email: String, password: String, displayName: String): BackendAuthOutcome<Unit> =
        postPublic("/api/v1/auth/signup", JSONObject().apply {
            put("email", email.trim().lowercase())
            put("password", password)
            if (displayName.isNotBlank()) put("displayName", displayName.trim())
        }) { Unit }

    suspend fun login(email: String, password: String): BackendAuthOutcome<BackendAuthSession> =
        postPublic("/api/v1/auth/login", JSONObject().apply {
            put("email", email.trim().lowercase())
            put("password", password)
        }, ::parseSession)

    suspend fun loginWithGoogle(idToken: String, rawNonce: String? = null): BackendAuthOutcome<BackendAuthSession> =
        postPublic("/api/v1/auth/google", JSONObject().apply {
            put("idToken", idToken)
            if (!rawNonce.isNullOrBlank()) put("nonce", rawNonce)
        }, ::parseSession)

    suspend fun refresh(refreshToken: String): BackendAuthOutcome<BackendAuthSession> =
        postPublic("/api/v1/auth/refresh", JSONObject().put("refreshToken", refreshToken), ::parseSession)

    suspend fun logout(accessToken: String): BackendAuthOutcome<Unit> =
        postAuthorized("/api/v1/auth/logout", accessToken, JSONObject()) { Unit }

    suspend fun resendVerification(email: String): BackendAuthOutcome<Unit> =
        postPublic("/api/v1/auth/resend", JSONObject().put("email", email.trim().lowercase())) { Unit }

    suspend fun recoverPassword(email: String): BackendAuthOutcome<Unit> =
        postPublic("/api/v1/auth/recover", JSONObject().put("email", email.trim().lowercase())) { Unit }

    suspend fun fetchMe(accessToken: String): BackendAuthOutcome<BackendRemoteProfile> = withContext(Dispatchers.IO) {
        val baseUrl = validatedBaseUrl() ?: return@withContext BackendAuthOutcome.Unconfigured
        val req = baseBuilder("$baseUrl/api/v1/me")
            .header("Authorization", "Bearer $accessToken")
            .get()
        attachAppCheck(req)
        execute(req.build()) { body ->
            val obj = JSONObject(body)
            val profile = obj.optJSONObject("profile")
            BackendRemoteProfile(
                uid = obj.optString("uid"),
                email = obj.optString("email").takeIf { it.isNotBlank() && it != "null" },
                displayName = profile?.optString("display_name").orEmpty(),
                coupleCode = obj.optString("coupleCode").takeIf { it.isNotBlank() && it != "null" },
                coupleStartDate = profile?.optString("couple_start_date")?.takeIf { it.isNotBlank() && it != "null" },
            )
        }
    }

    suspend fun updateMe(
        accessToken: String,
        displayName: String? = null,
        locale: String? = null,
        countryCode: String? = null,
        ianaTimezone: String? = null,
        coupleStartDate: String? = null,
    ): BackendAuthOutcome<Unit> {
        val body = JSONObject().apply {
            if (!displayName.isNullOrBlank()) put("displayName", displayName.trim().take(80))
            if (!locale.isNullOrBlank()) put("locale", if (locale.equals("vi", true)) "vi" else "en")
            if (!countryCode.isNullOrBlank()) put("countryCode", countryCode.trim().uppercase())
            if (!ianaTimezone.isNullOrBlank()) put("ianaTimezone", ianaTimezone.trim())
            if (coupleStartDate != null && Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(coupleStartDate)) {
                put("coupleStartDate", coupleStartDate)
            }
        }
        if (body.length() == 0) return BackendAuthOutcome.Success(Unit)
        return withContext(Dispatchers.IO) {
            val baseUrl = validatedBaseUrl() ?: return@withContext BackendAuthOutcome.Unconfigured
            val req = baseBuilder("$baseUrl/api/v1/me")
                .header("Authorization", "Bearer $accessToken")
                .put(body.toString().toRequestBody(JSON_MEDIA))
            attachAppCheck(req)
            execute(req.build()) { Unit }
        }
    }

    /** Xoá dữ liệu của tài khoản trên máy chủ. Gọi lại sau khi mất phản hồi mà tư cách thành viên đã hết thì coi như đã xoá. */
    suspend fun deleteMe(accessToken: String): BackendAuthOutcome<Unit> = withContext(Dispatchers.IO) {
        val baseUrl = validatedBaseUrl() ?: return@withContext BackendAuthOutcome.Unconfigured
        val req = baseBuilder("$baseUrl/api/v1/me").header("Authorization", "Bearer $accessToken").delete()
        attachAppCheck(req)
        val res = execute(req.build()) { Unit }
        if (res is BackendAuthOutcome.Error && res.code == "APP_MEMBERSHIP_REQUIRED") BackendAuthOutcome.Success(Unit) else res
    }

    suspend fun ensureCoupleCode(accessToken: String): BackendAuthOutcome<String> =
        postAuthorized("/api/v1/couple/code", accessToken, JSONObject()) { raw ->
            JSONObject(raw).optString("code")
        }

    private suspend fun <T> postPublic(
        path: String,
        payload: JSONObject,
        parser: (String) -> T,
    ): BackendAuthOutcome<T> = withContext(Dispatchers.IO) {
        val baseUrl = validatedBaseUrl() ?: return@withContext BackendAuthOutcome.Unconfigured
        val req = baseBuilder("$baseUrl$path").post(payload.toString().toRequestBody(JSON_MEDIA))
        attachAppCheck(req)
        execute(req.build(), parser)
    }

    private suspend fun <T> postAuthorized(
        path: String,
        accessToken: String,
        payload: JSONObject,
        parser: (String) -> T,
    ): BackendAuthOutcome<T> = withContext(Dispatchers.IO) {
        val baseUrl = validatedBaseUrl() ?: return@withContext BackendAuthOutcome.Unconfigured
        val req = baseBuilder("$baseUrl$path")
            .header("Authorization", "Bearer $accessToken")
            .post(payload.toString().toRequestBody(JSON_MEDIA))
        attachAppCheck(req)
        execute(req.build(), parser)
    }

    private fun baseBuilder(url: String): Request.Builder {
        val b = Request.Builder()
            .url(url)
            .header(VercelRemoteSyncGateway.HEADER_APP_ID, VercelRemoteSyncGateway.APP_ID_INLOVE)
        deviceHashProvider()?.trim()?.takeIf { it.length in 8..128 }?.let {
            b.header(VercelRemoteSyncGateway.HEADER_DEVICE_HASH, it)
        }
        return b
    }

    private suspend fun attachAppCheck(builder: Request.Builder) {
        appCheckTokenProvider()?.takeIf { it.isNotBlank() }?.let {
            builder.header("X-Firebase-AppCheck", it)
        }
    }

    private fun <T> execute(request: Request, parser: (String) -> T): BackendAuthOutcome<T> {
        return try {
            httpClient.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    BackendAuthOutcome.Success(parser(raw))
                } else {
                    mapHttpError(resp.code, raw)
                }
            }
        } catch (_: Exception) {
            BackendAuthOutcome.Error(
                code = "NETWORK",
                messageVi = "Không thể kết nối máy chủ InLove. Vui lòng kiểm tra mạng.",
                messageEn = "Unable to reach the InLove server. Please check your connection.",
                httpStatus = 0,
            )
        }
    }

    private fun parseSession(rawBody: String): BackendAuthSession {
        val obj = JSONObject(rawBody)
        val user = obj.getJSONObject("user")
        val expiresInSec = obj.optLong("expiresIn", 3600L).coerceAtLeast(60L)
        val confirmedAt = user.optString("emailConfirmedAt", "")
        return BackendAuthSession(
            accessToken = obj.getString("accessToken"),
            refreshToken = obj.getString("refreshToken"),
            expiresAtMs = clock() + expiresInSec * 1000L,
            uid = user.getString("id"),
            email = user.optString("email", "").trim().lowercase(),
            displayName = user.optString("displayName", "").trim(),
            emailVerified = confirmedAt.isNotBlank() && confirmedAt != "null",
        )
    }

    private fun mapHttpError(status: Int, rawBody: String): BackendAuthOutcome.Error {
        val code = runCatching { JSONObject(rawBody).optString("error") }.getOrDefault("").ifBlank { "HTTP_$status" }
        val (vi, en) = when (code) {
            "EMAIL_NOT_CONFIRMED" ->
                "Email chưa được xác nhận. Vui lòng kiểm tra hộp thư hoặc bấm gửi lại email xác nhận." to
                    "Email is not confirmed yet. Check your inbox or tap resend verification."
            "INVALID_CREDENTIALS" ->
                "Email hoặc mật khẩu không chính xác." to "Incorrect email or password."
            "WEAK_PASSWORD" ->
                "Mật khẩu chưa đủ mạnh (tối thiểu 6 ký tự)." to "Password does not meet security requirements."
            "RATE_LIMITED" ->
                "Bạn thao tác quá nhanh. Vui lòng đợi một lát rồi thử lại." to "Too many attempts. Please wait a moment."
            "ACCOUNT_SUSPENDED", "APP_ACCESS_BLOCKED", "USER_BANNED" ->
                "Tài khoản đang bị tạm khóa truy cập." to "This account is currently suspended."
            "SSO_NOT_ENABLED" ->
                "Máy chủ chưa bật đăng nhập SSO cho ứng dụng." to "Server SSO sign-in is not enabled."
            else ->
                "Yêu cầu đăng nhập thất bại ($code). Vui lòng thử lại." to "Authentication failed ($code). Please try again."
        }
        return BackendAuthOutcome.Error(code = code, messageVi = vi, messageEn = en, httpStatus = status)
    }

    private fun validatedBaseUrl(): String? =
        VercelRemoteSyncGateway.validateBackendBaseUrl(baseUrlProvider(), allowDebugHttp)

    companion object {
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }
}
