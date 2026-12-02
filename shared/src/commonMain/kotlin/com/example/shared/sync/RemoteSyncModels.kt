package com.example.shared.sync

import com.example.shared.monetization.RemoteAdPolicyConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.time.Instant

@Serializable
data class RemoteHolidayItem(
    val id: String = "",
    val code: String = "",
    val title_vi: String = "",
    val title_en: String = "",
    val description_vi: String = "",
    val description_en: String = "",
    val month: Int = 1,
    val day: Int = 1,
    val is_lunar: Boolean = false,
    val countries: List<String> = listOf("GLOBAL"),
    val category: String = "romantic",
    val lead_days: List<Int> = listOf(7, 3, 1, 0),
    val is_active: Boolean = true,
) {
    fun localizedTitle(isEnglish: Boolean): String =
        if (isEnglish) title_en.ifBlank { title_vi } else title_vi.ifBlank { title_en }
}

@Serializable
data class RemoteNotificationTemplate(
    val id: String = "",
    val category: String = "daily_spark",
    val countries: List<String> = listOf("GLOBAL"),
    val title_vi: String = "",
    val body_vi: String = "",
    val title_en: String = "",
    val body_en: String = "",
    val deeplink: String = "inlove://home",
    val priority: Int = 50,
    val is_active: Boolean = true,
)

@Serializable
data class RemoteVersions(
    val catalogVersion: Long = 1L,
    val holidaysVersion: Long = 1L,
    val notificationsVersion: Long = 1L,
)

@Serializable
data class RemoteEntitlementSummary(
    val pro: String = "none",
    val devicesOk: Boolean = true,
    val productId: String? = null,
    val expiresAt: String? = null,
    val entitlementJwt: String? = null,
    val isTestUser: Boolean = false,
    val adsOverride: String = "default",
    val source: String = "none",
) {
    /**
     * app-backend EntitlementView.pro: grant -> VIP, revoked -> force not VIP, anything else -> keep the store result
     * (null). A `grant` whose [expiresAt] is already past counts as `none`, so an offline device cannot stay VIP forever.
     * An unreadable date is ignored: the server stays authoritative.
     */
    fun vipOverride(nowMs: Long): Boolean? = when (pro) {
        "grant" -> if (isExpired(nowMs)) null else true
        "revoked" -> false
        else -> null
    }

    private fun isExpired(nowMs: Long): Boolean {
        val at = expiresAt?.let { runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull() } ?: return false
        return at <= nowMs
    }
}

/** A VIP purchase the store says this device owns, to be bound to the account on the server. */
data class StorePurchase(val productId: String, val purchaseToken: String)

@Serializable
data class PurchaseClaimPayload(
    val platform: String = "google",
    val productId: String,
    val purchaseToken: String,
    val deviceHash: String,
)

enum class PurchaseClaimResult { CLAIMED, REJECTED, RETRY }

/** [entitlement] is the server's answer on a 2xx claim, so VIP can follow the purchase without waiting for the next sync. */
data class PurchaseClaimOutcome(val result: PurchaseClaimResult, val entitlement: RemoteEntitlementSummary? = null)

/** 2xx = bound; 400/403 = the store or the device limit said no, retrying cannot help; everything else = try again later. */
fun claimResultForStatus(httpStatus: Int): PurchaseClaimResult = when (httpStatus) {
    in 200..299 -> PurchaseClaimResult.CLAIMED
    400, 403 -> PurchaseClaimResult.REJECTED
    else -> PurchaseClaimResult.RETRY
}

@Serializable
data class RemoteBootstrapPayload(
    val serverTimeMs: Long = 0L,
    val versions: RemoteVersions = RemoteVersions(),
    val adPolicy: RemoteAdPolicyConfig? = null,
    val holidays: List<RemoteHolidayItem> = emptyList(),
    val notificationTemplates: List<RemoteNotificationTemplate> = emptyList(),
    val entitlement: RemoteEntitlementSummary? = null,
)

@Serializable
data class PendingServerMutation(
    val mutationId: String,
    val kind: String,
    val payloadJson: String,
    val createdAtMs: Long,
    val attemptCount: Int = 0,
)

@Serializable
data class LocalRemoteSyncCache(
    val etag: String? = null,
    val versions: RemoteVersions = RemoteVersions(),
    val adPolicy: RemoteAdPolicyConfig = RemoteAdPolicyConfig(),
    val holidays: List<RemoteHolidayItem> = emptyList(),
    val templates: List<RemoteNotificationTemplate> = emptyList(),
    val serverEntitlement: RemoteEntitlementSummary? = null,
    val entitlementJwt: String? = null,
    val lastSyncedAtMs: Long = 0L,
    val pendingMutations: List<PendingServerMutation> = emptyList(),
)

@Serializable
data class DeviceRegistrationPayload(
    val deviceHash: String,
    val platform: String,
    val fcmToken: String? = null,
    val ianaTimezone: String,
    val countryCode: String,
    val locale: String,
    val preferredReminderHour: Int = 20,
    val remindersEnabled: Boolean = true,
    val coupleStartDate: String? = null,
    val appVersion: String = "1.1.0",
)

sealed interface RemoteBootstrapResult {
    data class Success(
        val payload: RemoteBootstrapPayload,
        val rawJson: String,
        val etag: String?,
    ) : RemoteBootstrapResult

    data object NotModified : RemoteBootstrapResult
    data object Unconfigured : RemoteBootstrapResult
    data class Failure(val reason: String) : RemoteBootstrapResult
}

interface RemoteSyncGateway {
    suspend fun fetchBootstrap(
        countryCode: String,
        locale: String,
        ifNoneMatch: String?,
    ): RemoteBootstrapResult

    suspend fun registerDevice(payload: DeviceRegistrationPayload): Boolean

    suspend fun flushMutations(mutations: List<PendingServerMutation>): List<String>

    suspend fun reportAdEvent(
        platform: String,
        countryCode: String,
        adFormat: String,
        event: String,
    ): Boolean

    suspend fun claimPurchase(purchase: StorePurchase, deviceHash: String): PurchaseClaimOutcome
}

interface RemoteSyncStore {
    suspend fun load(): LocalRemoteSyncCache
    suspend fun save(cache: LocalRemoteSyncCache)
}

object RemoteSyncJson {
    val codec: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        isLenient = true
    }

    /**
     * A cache written before app-backend (entitlement saved as isVip / revokedByAdmin) has no `pro` key. Its entitlement
     * is dropped rather than read as `none`: applying `none` would wipe the admin-revoke / tester state the device keeps
     * until the next bootstrap.
     */
    fun decodeCacheOrDefault(raw: String): LocalRemoteSyncCache =
        runCatching {
            val cache = codec.decodeFromString(LocalRemoteSyncCache.serializer(), raw)
            val ent = codec.parseToJsonElement(raw).jsonObject["serverEntitlement"] as? JsonObject
            if (ent != null && "pro" !in ent) cache.copy(serverEntitlement = null) else cache
        }.getOrElse { LocalRemoteSyncCache() }

    fun encodeCache(cache: LocalRemoteSyncCache): String =
        codec.encodeToString(LocalRemoteSyncCache.serializer(), cache)

    fun decodeBootstrapOrNull(raw: String): RemoteBootstrapPayload? =
        runCatching { codec.decodeFromString(RemoteBootstrapPayload.serializer(), raw) }.getOrNull()

    fun encodeDeviceRegistration(payload: DeviceRegistrationPayload): String =
        codec.encodeToString(DeviceRegistrationPayload.serializer(), payload)

    fun decodeEntitlementOrNull(raw: String): RemoteEntitlementSummary? =
        runCatching { codec.decodeFromString(RemoteEntitlementSummary.serializer(), raw) }.getOrNull()

    fun encodePurchaseClaim(payload: PurchaseClaimPayload): String =
        codec.encodeToString(PurchaseClaimPayload.serializer(), payload)
}
