package com.example.data.feedback

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Feedback ticket categories matching `POST /api/v1/feedback` contract.
 */
enum class FeedbackCategory(
    val wireValue: String,
    val labelVi: String,
    val labelEn: String,
) {
    BUG("bug", "Báo lỗi", "Bug"),
    FEATURE("feature", "Góp ý tính năng", "Feature"),
    BILLING("billing", "Gói Pro / Thanh toán", "Billing / Pro"),
    ACCOUNT("account", "Tài khoản & Đồng bộ", "Account / Sync"),
    OTHER("other", "Khác", "Other");

    companion object {
        fun fromWire(value: String?): FeedbackCategory =
            entries.firstOrNull { it.wireValue.equals(value?.trim(), ignoreCase = true) } ?: BUG
    }
}

/**
 * Ticket severity levels matching `POST /api/v1/feedback` contract.
 */
enum class FeedbackSeverity(
    val wireValue: String,
    val labelVi: String,
    val labelEn: String,
) {
    LOW("low", "Thấp", "Low"),
    MEDIUM("medium", "Trung bình", "Medium"),
    HIGH("high", "Cao", "High"),
    CRITICAL("critical", "Nghiêm trọng", "Critical");

    companion object {
        fun fromWire(value: String?): FeedbackSeverity =
            entries.firstOrNull { it.wireValue.equals(value?.trim(), ignoreCase = true) } ?: MEDIUM
    }
}

data class FeedbackTicketRequest(
    val category: FeedbackCategory = FeedbackCategory.BUG,
    val severity: FeedbackSeverity = FeedbackSeverity.MEDIUM,
    val subject: String = "",
    val message: String,
    val email: String = "",
    val supportCode: String = "",
    val platform: String = "android",
    val appVersion: String = "",
    val osVersion: String = "",
    val deviceModel: String = "",
    val screenName: String = "SettingsScreen",
    val attachmentUrl: String = "",
    val diagnostics: Map<String, String> = emptyMap(),
    val idempotencyKey: String = generateIdempotencyKey(),
) {
    fun validate(): Pair<String, String>? {
        val cleanMsg = message.trim()
        if (cleanMsg.length < MIN_MESSAGE_LEN) {
            return "Vui lòng mô tả chi tiết ít nhất $MIN_MESSAGE_LEN ký tự." to
                "Please enter at least $MIN_MESSAGE_LEN characters."
        }
        if (cleanMsg.length > MAX_MESSAGE_LEN) {
            return "Nội dung tối đa $MAX_MESSAGE_LEN ký tự." to
                "Message cannot exceed $MAX_MESSAGE_LEN characters."
        }
        val cleanEmail = email.trim()
        if (cleanEmail.isNotEmpty() && !EMAIL_REGEX.matches(cleanEmail)) {
            return "Email liên hệ chưa đúng định dạng." to
                "Please enter a valid contact email."
        }
        return null
    }

    fun toJson(): JSONObject {
        val cleanKey = sanitizeIdempotencyKey(idempotencyKey)
        return JSONObject().apply {
            put("category", category.wireValue)
            put("severity", severity.wireValue)
            put("subject", subject.trim().take(MAX_SUBJECT_LEN))
            put("message", message.trim().take(MAX_MESSAGE_LEN))
            put("email", email.trim().take(MAX_EMAIL_LEN))
            put("supportCode", supportCode.trim().take(MAX_SUPPORT_CODE_LEN))
            put("platform", platform.trim().lowercase().takeIf { it in ALLOWED_PLATFORMS } ?: "android")
            put("appVersion", appVersion.trim().take(MAX_APP_VERSION_LEN))
            put("osVersion", osVersion.trim().take(MAX_OS_VERSION_LEN))
            put("deviceModel", deviceModel.trim().take(MAX_DEVICE_MODEL_LEN))
            put("screenName", screenName.trim().take(MAX_SCREEN_NAME_LEN))
            val cleanAttachment = attachmentUrl.trim()
            if (cleanAttachment.startsWith("https://") || cleanAttachment.startsWith("/api/v1/media/")) {
                put("attachmentUrl", cleanAttachment.take(512))
            } else {
                put("attachmentUrl", "")
            }
            put("diagnostics", sanitizeDiagnosticsJson(diagnostics))
            put("idempotencyKey", cleanKey)
        }
    }

    companion object {
        const val MIN_MESSAGE_LEN = 5
        const val MAX_MESSAGE_LEN = 4000
        const val MAX_SUBJECT_LEN = 120
        const val MAX_EMAIL_LEN = 160
        const val MAX_SUPPORT_CODE_LEN = 16
        const val MAX_APP_VERSION_LEN = 32
        const val MAX_OS_VERSION_LEN = 64
        const val MAX_DEVICE_MODEL_LEN = 96
        const val MAX_SCREEN_NAME_LEN = 96
        const val MAX_DIAGNOSTICS_KEYS = 30
        const val MAX_DIAGNOSTICS_BYTES = 8192

        private val ALLOWED_PLATFORMS = setOf("android", "ios", "web", "")
        private val EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
        private val IDEMPOTENCY_REGEX = Regex("^[A-Za-z0-9._:-]{8,128}$")
        val TICKET_CODE_REGEX = Regex("^TKT-[A-Za-z0-9]{4,16}$")

        fun generateIdempotencyKey(): String =
            "inlove-${UUID.randomUUID().toString().replace("-", "").take(20)}"

        fun sanitizeIdempotencyKey(raw: String): String {
            val trimmed = raw.trim()
            return if (IDEMPOTENCY_REGEX.matches(trimmed)) trimmed else generateIdempotencyKey()
        }

        fun sanitizeDiagnosticsJson(raw: Map<String, String>): JSONObject {
            val obj = JSONObject()
            for ((k, v) in raw.entries.take(MAX_DIAGNOSTICS_KEYS)) {
                val cleanKey = k.trim().take(48)
                if (cleanKey.isBlank()) continue
                obj.put(cleanKey, v.trim().take(240))
                if (obj.toString().toByteArray(Charsets.UTF_8).size > MAX_DIAGNOSTICS_BYTES) {
                    obj.remove(cleanKey)
                    break
                }
            }
            return obj
        }
    }
}

data class FeedbackTicketReceipt(
    val id: String,
    val ticketCode: String,
    val status: String,
    val deduplicated: Boolean,
    val category: FeedbackCategory,
    val severity: FeedbackSeverity,
    val subject: String,
    val createdAtMs: Long,
)

data class FeedbackTicketStatus(
    val ticketCode: String,
    val category: String,
    val severity: String,
    val status: String,
    val createdAt: String,
    val updatedAt: String,
    val hasAdminResponse: Boolean,
    val publicReply: String = "",
)

sealed interface FeedbackSubmitOutcome {
    data class Success(val receipt: FeedbackTicketReceipt) : FeedbackSubmitOutcome
    data class ValidationError(val messageVi: String, val messageEn: String) : FeedbackSubmitOutcome
    data class Error(
        val code: String,
        val messageVi: String,
        val messageEn: String,
        val retryable: Boolean = true,
    ) : FeedbackSubmitOutcome
    data object Unconfigured : FeedbackSubmitOutcome
}

sealed interface FeedbackLookupOutcome {
    data class Success(val status: FeedbackTicketStatus) : FeedbackLookupOutcome
    data object InvalidCode : FeedbackLookupOutcome
    data object NotFound : FeedbackLookupOutcome
    data class Error(
        val code: String,
        val messageVi: String,
        val messageEn: String,
        val retryable: Boolean = true,
    ) : FeedbackLookupOutcome
    data object Unconfigured : FeedbackLookupOutcome
}

/**
 * Local bounded persistence of submitted ticket receipts so users can revisit and poll `ticketCode` status.
 */
class FeedbackReceiptStore(
    private val prefs: SharedPreferences,
) {
    fun loadAll(): List<FeedbackTicketReceipt> {
        val raw = prefs.getString(KEY_RECEIPTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val ticketCode = obj.optString("ticketCode")
                    if (ticketCode.isBlank()) continue
                    add(
                        FeedbackTicketReceipt(
                            id = obj.optString("id"),
                            ticketCode = ticketCode,
                            status = obj.optString("status", "open"),
                            deduplicated = obj.optBoolean("deduplicated", false),
                            category = FeedbackCategory.fromWire(obj.optString("category")),
                            severity = FeedbackSeverity.fromWire(obj.optString("severity")),
                            subject = obj.optString("subject"),
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(receipt: FeedbackTicketReceipt): List<FeedbackTicketReceipt> {
        val next = (listOf(receipt) + loadAll().filterNot { it.ticketCode == receipt.ticketCode })
            .take(MAX_STORED)
        val arr = JSONArray()
        next.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("ticketCode", item.ticketCode)
                    put("status", item.status)
                    put("deduplicated", item.deduplicated)
                    put("category", item.category.wireValue)
                    put("severity", item.severity.wireValue)
                    put("subject", item.subject)
                    put("createdAtMs", item.createdAtMs)
                }
            )
        }
        prefs.edit().putString(KEY_RECEIPTS, arr.toString()).apply()
        return next
    }

    fun updateStatus(ticketCode: String, newStatus: String): List<FeedbackTicketReceipt> {
        val updated = loadAll().map { item ->
            if (item.ticketCode.equals(ticketCode, ignoreCase = true)) item.copy(status = newStatus) else item
        }
        val arr = JSONArray()
        updated.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("ticketCode", item.ticketCode)
                    put("status", item.status)
                    put("deduplicated", item.deduplicated)
                    put("category", item.category.wireValue)
                    put("severity", item.severity.wireValue)
                    put("subject", item.subject)
                    put("createdAtMs", item.createdAtMs)
                }
            )
        }
        prefs.edit().putString(KEY_RECEIPTS, arr.toString()).apply()
        return updated
    }

    companion object {
        private const val KEY_RECEIPTS = "feedback_receipts_v1"
        private const val MAX_STORED = 10
    }
}

sealed interface BackendHealthOutcome {
    data class Connected(val appId: String = "inlove", val status: String = "ok") : BackendHealthOutcome
    data class Offline(val reasonVi: String, val reasonEn: String) : BackendHealthOutcome
    data object Unconfigured : BackendHealthOutcome
}
