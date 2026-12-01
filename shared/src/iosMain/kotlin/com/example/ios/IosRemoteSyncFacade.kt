package com.example.ios

import com.example.shared.monetization.AdDecision
import com.example.shared.monetization.AdPlacementPolicy
import com.example.shared.monetization.AdPlacementType
import com.example.shared.monetization.AdSessionState
import com.example.shared.monetization.RemoteAdPolicyConfig
import com.example.shared.sync.LocalRemoteSyncCache
import com.example.shared.sync.RemoteSyncJson

/**
 * Pure KMP bridge for iOS offline-first remote sync cache and remote ad policy evaluation.
 */
class IosRemoteSyncFacade { // no-throw: stateless codec & policy facade

    fun decodeCacheJson(rawJson: String): String { // no-throw: falls back to default cache on malformed JSON
        val cache = RemoteSyncJson.decodeCacheOrDefault(rawJson)
        return RemoteSyncJson.encodeCache(cache)
    }

    @Throws(Exception::class)
    fun parseBootstrapToCacheJson(
        existingCacheJson: String,
        bootstrapJson: String,
        etag: String?,
        nowMs: Long,
    ): String {
        val existing = RemoteSyncJson.decodeCacheOrDefault(existingCacheJson)
        val payload = RemoteSyncJson.decodeBootstrapOrNull(bootstrapJson)
            ?: throw IllegalArgumentException("Invalid bootstrap JSON")
        val updated = LocalRemoteSyncCache(
            etag = etag ?: existing.etag,
            versions = payload.versions,
            adPolicy = payload.adPolicy?.clamped() ?: existing.adPolicy,
            holidays = payload.holidays,
            templates = payload.notificationTemplates,
            entitlementJwt = payload.entitlement?.entitlementJwt ?: existing.entitlementJwt,
            lastSyncedAtMs = nowMs,
            pendingMutations = existing.pendingMutations,
        )
        return RemoteSyncJson.encodeCache(updated)
    }

    @Throws(Exception::class)
    fun evaluateIosAdJson(
        placementName: String,
        isVip: Boolean,
        hasConsent: Boolean,
        isCelebrationDay: Boolean,
        rewardedAdFreeUntilMs: Long,
        sessionStartedAtMs: Long,
        lastInterstitialShownAtMs: Long,
        interstitialsShownThisSession: Int,
        nowMs: Long,
        remoteAdPolicyJson: String,
    ): String {
        val type = runCatching { AdPlacementType.valueOf(placementName) }
            .getOrDefault(AdPlacementType.BANNER)
        val policy = runCatching {
            RemoteSyncJson.codec.decodeFromString(RemoteAdPolicyConfig.serializer(), remoteAdPolicyJson)
        }.getOrElse { RemoteAdPolicyConfig() }
        val state = AdSessionState(
            isVip = isVip,
            hasConsent = hasConsent,
            sessionStartedAtMs = sessionStartedAtMs,
            lastInterstitialShownAtMs = lastInterstitialShownAtMs,
            interstitialsShownThisSession = interstitialsShownThisSession,
            isCelebrationDay = isCelebrationDay,
            rewardedAdFreeUntilMs = rewardedAdFreeUntilMs,
        )
        val decision = AdPlacementPolicy.evaluate(type, state, nowMs, policy, isAndroid = false)
        return RemoteSyncJson.codec.encodeToString(AdDecision.serializer(), decision)
    }
}
