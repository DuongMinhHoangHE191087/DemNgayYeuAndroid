package com.example.shared.monetization

/**
 * InLove placement list (contract section 4). The key is the SDK slot name, so the same key is the
 * `adScenario` key and the appplugin placement.
 */
object AdPlacementCatalog {
    const val BN_DEFAULT = "bn_default"
    const val BN_COLLAPSIBLE = "bn_collapsible"
    const val RECT_SETTINGS = "rect_settings"
    const val NT_MEMORIES = "nt_memories"
    const val FULL_DEFAULT = "full_default"
    const val GIFT_ADFREE = "gift_adfree"
    const val RWI_DEFAULT = "rwi_default"
    const val FULL_SPLASH = "full_splash"
    const val FULL_RESUME = "full_resume"

    /** One native ad after every 8 list items unless the scenario says otherwise. */
    const val DEFAULT_NATIVE_EVERY_N = 8

    data class Entry(val key: String, val format: AdFormat, val screen: String, val position: AdPosition?)

    val ALL: List<Entry> = listOf(
        Entry(BN_DEFAULT, AdFormat.BANNER, "Khung chính", AdPosition.TOP),
        Entry(BN_COLLAPSIBLE, AdFormat.BANNER_COLLAPSIBLE, "Màn kỷ niệm", AdPosition.BOTTOM),
        Entry(RECT_SETTINGS, AdFormat.RECT, "Cuối Cài đặt", AdPosition.INLINE),
        Entry(NT_MEMORIES, AdFormat.NATIVE, "Danh sách kỷ niệm", AdPosition.INLINE),
        Entry(FULL_DEFAULT, AdFormat.INTERSTITIAL, "Sau khi lưu kỷ niệm", null),
        Entry(GIFT_ADFREE, AdFormat.REWARDED, "Tắt quảng cáo 24 giờ", null),
        Entry(RWI_DEFAULT, AdFormat.REWARDED_INTERSTITIAL, "Sau khi lưu kỷ niệm", null),
        Entry(FULL_SPLASH, AdFormat.APP_OPEN, "Khởi động nguội", null),
        Entry(FULL_RESUME, AdFormat.APP_OPEN, "Quay lại app", null),
    )

    fun formatOf(key: String): AdFormat? = ALL.firstOrNull { it.key == key }?.format

    /** The cold-start slot is shown at the start of a session, so the session warmup cannot apply to it. */
    fun skipsWarmup(key: String): Boolean = key == FULL_SPLASH

    fun nativeEveryN(scenario: RemoteAdScenario, key: String = NT_MEMORIES): Int =
        scenario.forPlacement(key, AdFormat.NATIVE)?.everyN ?: DEFAULT_NATIVE_EVERY_N
}
