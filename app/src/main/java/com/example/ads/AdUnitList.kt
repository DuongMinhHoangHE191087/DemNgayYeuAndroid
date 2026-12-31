package com.example.ads

import android.content.Context
import com.example.shared.monetization.AdFormat

/**
 * Parser for the ad-unit strings appplugin reads from `admob_*` resources:
 * `placement,ca-app-pub-xxx/yyy#placement2,ca-app-pub-xxx/zzz`. A slot with no entry here has no ID.
 */
object AdUnitList {
    fun placements(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (part in raw.split('#')) {
            val name = part.substringBefore(',', "").trim()
            val unit = part.substringAfter(',', "").trim()
            if (name.isNotEmpty() && unit.isNotEmpty()) out[name] = unit
        }
        return out
    }

    fun has(raw: String?, placement: String): Boolean = placements(raw).containsKey(placement)

    /** The appplugin resource that lists the units of [format]. */
    fun resourceName(format: AdFormat): String = when (format) {
        AdFormat.BANNER, AdFormat.BANNER_COLLAPSIBLE -> "admob_banner"
        AdFormat.RECT -> "admob_rect"
        AdFormat.NATIVE -> "admob_native"
        AdFormat.INTERSTITIAL -> "admob_full"
        AdFormat.REWARDED -> "admob_gift"
        AdFormat.REWARDED_INTERSTITIAL -> "admob_rwi"
        AdFormat.APP_OPEN -> "admob_openad"
    }
}

/** Answers "does this slot have an ad unit in this build?". A missing unit means the slot is simply absent. */
fun interface AdUnitLookup {
    fun has(format: AdFormat, placement: String): Boolean

    companion object {
        val None = AdUnitLookup { _, _ -> false }
    }
}

/** Reads the same `admob_*` string resources appplugin reads, so app and SDK always agree on which slots exist. */
class ResourceAdUnitLookup(context: Context) : AdUnitLookup {
    private val resources = context.applicationContext.resources
    private val packageName = context.applicationContext.packageName

    private fun string(name: String): String? {
        val id = resources.getIdentifier(name, "string", packageName)
        return if (id == 0) null else runCatching { resources.getString(id) }.getOrNull()
    }

    private fun collapsibleListed(placement: String): Boolean {
        val id = resources.getIdentifier("ads_collapsible_placements", "array", packageName)
        if (id == 0) return false
        return runCatching { resources.getStringArray(id).any { it == placement } }.getOrDefault(false)
    }

    override fun has(format: AdFormat, placement: String): Boolean {
        if (!AdUnitList.has(string(AdUnitList.resourceName(format)), placement)) return false
        // The SDK only makes a banner collapsible when its slot is listed in ads_collapsible_placements.
        return format != AdFormat.BANNER_COLLAPSIBLE || collapsibleListed(placement)
    }
}
