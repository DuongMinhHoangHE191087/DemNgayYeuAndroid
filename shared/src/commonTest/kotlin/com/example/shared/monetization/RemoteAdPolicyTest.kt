package com.example.shared.monetization

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RemoteAdPolicyTest {

    @Test
    fun remoteDisableBlocksAllPlacementsForPlatform() {
        val state = AdSessionState(
            isVip = false,
            hasConsent = true,
            sessionStartedAtMs = 0L,
        )
        val cfg = RemoteAdPolicyConfig(androidAdsEnabled = false, iosAdsEnabled = true)

        val androidDecision = AdPlacementPolicy.evaluate(
            AdPlacementType.BANNER,
            state,
            nowMs = 100_000L,
            remoteConfig = cfg,
            isAndroid = true,
        )
        assertFalse(androidDecision.allowed)
        assertEquals(AdBlockReason.REMOTE_DISABLED, androidDecision.blockReason)

        val iosDecision = AdPlacementPolicy.evaluate(
            AdPlacementType.BANNER,
            state,
            nowMs = 100_000L,
            remoteConfig = cfg,
            isAndroid = false,
        )
        assertTrue(iosDecision.allowed)
    }

    @Test
    fun rewardedAdFreeWindowBlocksAdsUntilExpiry() {
        val state = AdSessionState(
            isVip = false,
            hasConsent = true,
            sessionStartedAtMs = 0L,
            rewardedAdFreeUntilMs = 200_000L,
        )
        val blocked = AdPlacementPolicy.evaluate(
            AdPlacementType.INTERSTITIAL,
            state,
            nowMs = 150_000L,
            remoteConfig = RemoteAdPolicyConfig(interstitialEnabled = true),
            isAndroid = true,
        )
        assertFalse(blocked.allowed)
        assertEquals(AdBlockReason.REWARDED_AD_FREE_ACTIVE, blocked.blockReason)

        val allowedAfterExpiry = AdPlacementPolicy.evaluate(
            AdPlacementType.INTERSTITIAL,
            state,
            nowMs = 250_000L,
            remoteConfig = RemoteAdPolicyConfig(interstitialEnabled = true),
            isAndroid = true,
        )
        assertTrue(allowedAfterExpiry.allowed)
    }

    @Test
    fun clampedEnforcesSafeMinimumCooldowns() {
        val unsafe = RemoteAdPolicyConfig(
            sessionWarmupMs = 0L,
            interstitialCooldownMs = 1_000L,
            maxInterstitialsPerSession = 99,
        ).clamped()
        assertEquals(30_000L, unsafe.sessionWarmupMs)
        assertEquals(60_000L, unsafe.interstitialCooldownMs)
        assertEquals(5, unsafe.maxInterstitialsPerSession)
    }
}
