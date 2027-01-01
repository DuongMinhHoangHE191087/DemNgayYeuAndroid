package com.example.shared.sync

import com.example.shared.monetization.RemoteAdPolicyConfig
import com.example.shared.monetization.RemoteAdScenario
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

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
    val isVip: Boolean = false,
    val activeProductId: String? = null,
    val expiresAt: String? = null,
    val revokedByAdmin: Boolean = false,
    val isTestUser: Boolean = false,
    val adsOverride: String = "default",
    val entitlementSource: String = "none",
    val entitlementJwt: String? = null,
)

@Serializable
data class RemoteGiftAiCapability(
    val serverEnabled: Boolean = false,
    val hasServerKey: Boolean = false,
    val allowByokFallback: Boolean = true,
    val model: String = "gemini-2.5-flash",
    val freeDailyLimit: Int = 3,
    val vipDailyLimit: Int = 30,
) {
    val isServerReady: Boolean
        get() = serverEnabled && hasServerKey
}

@Serializable
data class RemoteCoupleSnapshot(
    val id: String = "",
    val status: String = "",
    val start_date: String? = null,
    val sync_version: Long = 1L,
)

@Serializable
data class RemoteAdUnitsPlatform(
    val banner: String? = null,
    val interstitial: String? = null,
    val rewarded: String? = null,
    val app_open: String? = null,
    val native: String? = null,
    val rewarded_interstitial: String? = null,
)

@Serializable
data class RemoteAdUnitsBundle(
    val android: RemoteAdUnitsPlatform? = null,
    val ios: RemoteAdUnitsPlatform? = null,
)

/**
 * Validates and resolves AdMob unit IDs from `sync/bootstrap` `adUnits` with build-type safety.
 * Release builds strictly reject Google's sample test publisher ID (`3940256099942544`).
 */
object RemoteAdUnitsResolver {
    private const val GOOGLE_TEST_PUBLISHER = "3940256099942544"
    private val AD_UNIT_REGEX = Regex("""^ca-app-pub-\d{16}/\d{10}$""")

    fun isValidUnitId(raw: String?, isDebugBuild: Boolean): Boolean {
        val trimmed = raw?.trim().orEmpty()
        if (!AD_UNIT_REGEX.matches(trimmed)) return false
        if (!isDebugBuild && trimmed.contains(GOOGLE_TEST_PUBLISHER)) return false
        return true
    }

    fun resolveUnit(remoteCandidate: String?, fallbackBuildConfig: String, isDebugBuild: Boolean): String {
        val remoteTrimmed = remoteCandidate?.trim().orEmpty()
        if (isValidUnitId(remoteTrimmed, isDebugBuild)) return remoteTrimmed
        val fallbackTrimmed = fallbackBuildConfig.trim()
        if (isValidUnitId(fallbackTrimmed, isDebugBuild)) return fallbackTrimmed
        return ""
    }

    fun resolveAndroid(
        bundle: RemoteAdUnitsBundle?,
        fallback: RemoteAdUnitsPlatform,
        isDebugBuild: Boolean,
    ): RemoteAdUnitsPlatform {
        val remote = bundle?.android
        return RemoteAdUnitsPlatform(
            banner = resolveUnit(remote?.banner, fallback.banner.orEmpty(), isDebugBuild).ifBlank { null },
            interstitial = resolveUnit(remote?.interstitial, fallback.interstitial.orEmpty(), isDebugBuild).ifBlank { null },
            rewarded = resolveUnit(remote?.rewarded, fallback.rewarded.orEmpty(), isDebugBuild).ifBlank { null },
            app_open = resolveUnit(remote?.app_open, fallback.app_open.orEmpty(), isDebugBuild).ifBlank { null },
            native = resolveUnit(remote?.native, fallback.native.orEmpty(), isDebugBuild).ifBlank { null },
            rewarded_interstitial = resolveUnit(remote?.rewarded_interstitial, fallback.rewarded_interstitial.orEmpty(), isDebugBuild).ifBlank { null },
        )
    }
}

@Serializable
data class RemoteBootstrapPayload(
    val serverTimeMs: Long = 0L,
    val versions: RemoteVersions = RemoteVersions(),
    val adPolicy: RemoteAdPolicyConfig? = null,
    val adUnits: RemoteAdUnitsBundle? = null,
    /** Raw `adScenario`; read through [scenario] so one bad entry never breaks the sync. */
    val adScenario: JsonElement? = null,
    val holidays: List<RemoteHolidayItem> = emptyList(),
    val notificationTemplates: List<RemoteNotificationTemplate> = emptyList(),
    val entitlement: RemoteEntitlementSummary? = null,
    val giftAi: RemoteGiftAiCapability? = null,
    val coupleSnapshot: RemoteCoupleSnapshot? = null,
    val featureFlags: Map<String, Boolean> = emptyMap(),
) {
    fun scenario(): RemoteAdScenario = RemoteAdScenario.fromJson(adScenario)

    fun hasScenario(): Boolean = adScenario != null
}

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
    val adScenario: RemoteAdScenario = RemoteAdScenario(),
    val adUnits: RemoteAdUnitsBundle = RemoteAdUnitsBundle(),
    val holidays: List<RemoteHolidayItem> = emptyList(),
    val templates: List<RemoteNotificationTemplate> = emptyList(),
    val serverEntitlement: RemoteEntitlementSummary? = null,
    val entitlementJwt: String? = null,
    val giftAiCapability: RemoteGiftAiCapability = RemoteGiftAiCapability(),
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

    suspend fun fetchGiftAiStatus(): RemoteGiftAiCapability? = null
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

    fun decodeCacheOrDefault(raw: String): LocalRemoteSyncCache =
        runCatching { codec.decodeFromString(LocalRemoteSyncCache.serializer(), raw) }
            .getOrElse { LocalRemoteSyncCache() }

    fun encodeCache(cache: LocalRemoteSyncCache): String =
        codec.encodeToString(LocalRemoteSyncCache.serializer(), cache)

    fun decodeBootstrapOrNull(raw: String): RemoteBootstrapPayload? =
        runCatching { codec.decodeFromString(RemoteBootstrapPayload.serializer(), raw) }.getOrNull()

    fun encodeDeviceRegistration(payload: DeviceRegistrationPayload): String =
        codec.encodeToString(DeviceRegistrationPayload.serializer(), payload)
}
