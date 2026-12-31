package com.example.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryGridAdsTest {

    private fun layout(count: Int, everyN: Int, maxAds: Int = 3): String =
        withNativeAds((1..count).toList(), { it }, everyN, maxAds).joinToString(",") { if (it.isAd) "AD" else it.item.toString() }

    @Test
    fun oneAdAfterEveryNItemsButNeverTrailing() {
        assertEquals("1,2,3,AD,4,5,6,AD,7", layout(7, 3))
        assertEquals("1,2,3,AD,4,5,6", layout(6, 3))
        assertEquals("1,2", layout(2, 3))
        assertEquals("", layout(0, 3))
    }

    @Test
    fun adsAreCappedPerList() {
        assertEquals(3, withNativeAds((1..40).toList(), { it }, 2, 3).count { it.isAd })
        assertEquals(0, withNativeAds((1..40).toList(), { it }, 2, 0).count { it.isAd })
    }

    @Test
    fun adRowsSpanTheFullWidthAndHaveUniqueKeys() {
        val rows = withNativeAds((1..30).toList(), { it }, 5, 3)
        rows.filter { it.isAd }.forEach { assertEquals(2, it.span) }
        rows.filter { !it.isAd }.forEach { assertEquals(1, it.span) }
        assertEquals(rows.size, rows.map { it.key }.toSet().size)
        assertTrue(rows.first().item != null)
        assertFalse(rows.last().isAd)
    }

    @Test
    fun everyNBelowOneIsTreatedAsOne() {
        assertEquals("1,AD,2,AD,3", layout(3, 0))
    }
}
