package com.example.ads

import com.example.shared.monetization.AdFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdUnitListTest {

    @Test
    fun parsesSdkSyntax() {
        val raw = "bn_default,ca-app-pub-1234567890123456/1111111111#bn_collapsible,ca-app-pub-1234567890123456/2222222222"
        val map = AdUnitList.placements(raw)
        assertEquals(listOf("bn_default", "bn_collapsible"), map.keys.toList())
        assertEquals("ca-app-pub-1234567890123456/2222222222", map["bn_collapsible"])
    }

    @Test
    fun blankMalformedOrUnitlessEntriesAreNoSlot() {
        assertTrue(AdUnitList.placements(null).isEmpty())
        assertTrue(AdUnitList.placements("").isEmpty())
        assertTrue(AdUnitList.placements("   ").isEmpty())
        assertFalse(AdUnitList.has("rect_settings,", "rect_settings"))
        assertFalse(AdUnitList.has(",ca-app-pub-1234567890123456/1", "rect_settings"))
        assertFalse(AdUnitList.has("rect_settings", "rect_settings"))
        assertTrue(AdUnitList.has("x,1#rect_settings,ca-app-pub-1234567890123456/9", "rect_settings"))
        assertFalse(AdUnitList.has("x,1", "rect_settings"))
    }

    @Test
    fun everyFormatMapsToTheSdkResource() {
        assertEquals("admob_banner", AdUnitList.resourceName(AdFormat.BANNER))
        assertEquals("admob_banner", AdUnitList.resourceName(AdFormat.BANNER_COLLAPSIBLE))
        assertEquals("admob_rect", AdUnitList.resourceName(AdFormat.RECT))
        assertEquals("admob_native", AdUnitList.resourceName(AdFormat.NATIVE))
        assertEquals("admob_full", AdUnitList.resourceName(AdFormat.INTERSTITIAL))
        assertEquals("admob_gift", AdUnitList.resourceName(AdFormat.REWARDED))
        assertEquals("admob_rwi", AdUnitList.resourceName(AdFormat.REWARDED_INTERSTITIAL))
        assertEquals("admob_openad", AdUnitList.resourceName(AdFormat.APP_OPEN))
    }
}
