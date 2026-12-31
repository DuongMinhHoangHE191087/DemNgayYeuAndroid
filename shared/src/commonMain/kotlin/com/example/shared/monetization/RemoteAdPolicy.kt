package com.example.shared.monetization

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Remote ad configuration synchronized from the standalone server (`/api/v1/sync/bootstrap`).
 * Clamped via [clamped] so misconfiguration can never disable warmup/cooldown protections.
 *
 * Missing keys default to what InLove shows today: ONLY the banner is on. Every other format
 * (including app open) stays off until the server sends its switch.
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
    val appOpenEnabled: Boolean = false,
    val interstitialEnabled: Boolean = false,
    val rewardedEnabled: Boolean = false,
    val collapsibleEnabled: Boolean = false,
    val rectEnabled: Boolean = false,
    val nativeEnabled: Boolean = false,
    val rewardedInterstitialEnabled: Boolean = false,
) {
    fun clamped(): RemoteAdPolicyConfig = copy(
        sessionWarmupMs = sessionWarmupMs.coerceIn(30_000L, 300_000L),
        interstitialCooldownMs = interstitialCooldownMs.coerceIn(60_000L, 600_000L),
        maxInterstitialsPerSession = maxInterstitialsPerSession.coerceIn(0, 5),
        rewardedAdFreeHours = rewardedAdFreeHours.coerceIn(1, 72),
    )

    fun isPlatformEnabled(isAndroid: Boolean): Boolean =
        if (isAndroid) androidAdsEnabled else iosAdsEnabled

    fun isFormatEnabled(format: AdFormat): Boolean = when (format) {
        AdFormat.BANNER -> bannerEnabled
        AdFormat.BANNER_COLLAPSIBLE -> collapsibleEnabled
        AdFormat.RECT -> rectEnabled
        AdFormat.NATIVE -> nativeEnabled
        AdFormat.INTERSTITIAL -> interstitialEnabled
        AdFormat.REWARDED -> rewardedEnabled
        AdFormat.REWARDED_INTERSTITIAL -> rewardedInterstitialEnabled
        AdFormat.APP_OPEN -> appOpenEnabled
    }
}

@Serializable
enum class AdPosition {
    @SerialName("top") TOP,
    @SerialName("bottom") BOTTOM,
    @SerialName("inline") INLINE;

    companion object {
        fun fromWire(value: String): AdPosition? = entries.firstOrNull { it.name.lowercase() == value }
    }
}

/** One placement entry of the server `adScenario` (contract section 3). Only [format] and [enabled] are required on the wire. */
@Serializable
data class AdPlacementScenario(
    val format: AdFormat,
    val enabled: Boolean = true,
    val screen: String = "",
    val position: AdPosition? = null,
    val showRatePct: Int = 100,
    val everyN: Int? = null,
    val cooldownSec: Int = 0,
    val sessionCap: Int = 0,
    val dailyCap: Int = 0,
)

/**
 * Per-placement scenario from the server. Entries that are unknown or out of range are dropped (the app then
 * uses its own default for that placement), never the whole scenario.
 */
@Serializable
data class RemoteAdScenario(val placements: Map<String, AdPlacementScenario> = emptyMap()) {

    /** The entry for [key], or null when absent or when it was written for a different format. */
    fun forPlacement(key: String, format: AdFormat): AdPlacementScenario? =
        placements[key]?.takeIf { it.format == format }

    companion object {
        const val MAX_PLACEMENTS = 40
        private val KEY_PATTERN = Regex("^[a-z][a-z0-9_]{1,39}$")
        private val POSITIONED = setOf(AdFormat.BANNER, AdFormat.BANNER_COLLAPSIBLE, AdFormat.RECT, AdFormat.NATIVE)

        /** Tolerant reader for `{ "placements": { ... } }`; anything unreadable gives an empty scenario. */
        fun fromJson(element: JsonElement?): RemoteAdScenario {
            val placements = (element as? JsonObject)?.get("placements") as? JsonObject ?: return RemoteAdScenario()
            val out = LinkedHashMap<String, AdPlacementScenario>()
            for ((key, value) in placements) {
                if (out.size >= MAX_PLACEMENTS) break
                if (!KEY_PATTERN.matches(key)) continue
                parseEntry(value)?.let { out[key] = it }
            }
            return RemoteAdScenario(out)
        }

        private fun parseEntry(value: JsonElement): AdPlacementScenario? {
            val obj = value as? JsonObject ?: return null
            val format = (obj["format"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.let(AdFormat::fromWire) ?: return null
            val enabled = (obj["enabled"] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull ?: return null
            val position = when (val raw = obj["position"]) {
                null, JsonNull -> null
                else -> {
                    val p = (raw as? JsonPrimitive)?.takeIf { it.isString }?.content?.let(AdPosition::fromWire) ?: return null
                    if (format !in POSITIONED) return null
                    p
                }
            }
            val screen = when (val raw = obj["screen"]) {
                null, JsonNull -> ""
                else -> (raw as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.length <= 40 } ?: return null
            }
            val rate = intField(obj, "showRatePct", 0..100) ?: return null
            val everyN = intField(obj, "everyN", 1..50) ?: return null
            val cooldown = intField(obj, "cooldownSec", 0..3600) ?: return null
            val sessionCap = intField(obj, "sessionCap", 0..50) ?: return null
            val dailyCap = intField(obj, "dailyCap", 0..200) ?: return null
            return AdPlacementScenario(
                format = format,
                enabled = enabled,
                screen = screen,
                position = position,
                showRatePct = rate.value ?: 100,
                everyN = everyN.value,
                cooldownSec = cooldown.value ?: 0,
                sessionCap = sessionCap.value ?: 0,
                dailyCap = dailyCap.value ?: 0,
            )
        }

        /** An optional bounded integer: absent or null gives [IntField] with null, a bad value gives null (entry dropped). */
        private fun intField(obj: JsonObject, name: String, range: IntRange): IntField? {
            val raw = obj[name]
            if (raw == null || raw == JsonNull) return IntField(null)
            val number = (raw as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull ?: return null
            return if (number in range) IntField(number) else null
        }

        private class IntField(val value: Int?)
    }
}
