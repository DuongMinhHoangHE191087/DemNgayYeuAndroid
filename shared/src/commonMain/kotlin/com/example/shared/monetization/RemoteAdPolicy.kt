package com.example.shared.monetization

import kotlinx.serialization.Serializable

/**
 * Remote ad configuration synchronized from the standalone server (`/api/v1/sync/bootstrap`).
 * Clamped via [clamped] so misconfiguration can never disable warmup/cooldown protections.
 */
@Serializable
data class RemoteAdPolicyConfig(
    val androidAdsEnabled: Boolean = true,
    val iosAdsEnabled: Boolean = true,
    val sessionWarmupMs: Long = 60_000L,
    val interstitialCooldownMs: Long = 120_000L,
    val maxInterstitialsPerSession: Int = 3,
    val rewardedAdFreeHours: Int = 24,
    val bannerEnabled: Boolean = true,
    val appOpenEnabled: Boolean = true,
) {
    fun clamped(): RemoteAdPolicyConfig = copy(
        sessionWarmupMs = sessionWarmupMs.coerceIn(30_000L, 300_000L),
        interstitialCooldownMs = interstitialCooldownMs.coerceIn(60_000L, 600_000L),
        maxInterstitialsPerSession = maxInterstitialsPerSession.coerceIn(0, 5),
        rewardedAdFreeHours = rewardedAdFreeHours.coerceIn(1, 72),
    )

    fun isPlatformEnabled(isAndroid: Boolean): Boolean =
        if (isAndroid) androidAdsEnabled else iosAdsEnabled
}
