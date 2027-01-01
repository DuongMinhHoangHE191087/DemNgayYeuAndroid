package com.example.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdUsageTrackerTest {

    @Test
    fun countsShownPerPlacementAndResetsTheDailyCountAtMidnightUtc() {
        var now = 86_400_000L * 10 + 1_000L
        val t = AdUsageTracker { now }
        t.recordShown("rect_settings")
        t.recordShown("rect_settings")
        t.recordShown("nt_memories")
        val u = t.usage("rect_settings")
        assertEquals(2, u.shownThisSession)
        assertEquals(2, u.shownToday)
        assertEquals(now, u.lastShownAtMs)
        assertEquals(1, t.usage("nt_memories").shownThisSession)

        now += 86_400_000L
        val next = t.usage("rect_settings")
        assertEquals(2, next.shownThisSession)
        assertEquals(0, next.shownToday)
    }

    @Test
    fun opportunitiesAreCountedPerPlacementFromOne() {
        val t = AdUsageTracker { 0L }
        assertEquals(1, t.nextOpportunity("full_default"))
        assertEquals(2, t.nextOpportunity("full_default"))
        assertEquals(1, t.nextOpportunity("rwi_default"))
        assertEquals(2, t.usage("full_default", 2).opportunityIndex)
    }

    @Test
    fun appOpenGuardIsOneShotAndExpires() {
        AppOpenGuard.resetForTest()
        AppOpenGuard.sdkSuppress = { }
        assertFalse(AppOpenGuard.consume(0L))
        AppOpenGuard.beforeExternalFlow(1_000L)
        assertTrue(AppOpenGuard.consume(1_001L))
        assertFalse("one shot", AppOpenGuard.consume(1_002L))
        AppOpenGuard.beforeExternalFlow(1_000L)
        assertFalse("expired flag must not swallow a later resume", AppOpenGuard.consume(1_000L + AppOpenGuard.TTL_MS))
        AppOpenGuard.resetForTest()
    }

    @Test
    fun appOpenGuardTellsTheSdkToo() {
        AppOpenGuard.resetForTest()
        var told = 0L
        AppOpenGuard.sdkSuppress = { told = it }
        AppOpenGuard.beforeExternalFlow(0L)
        assertTrue(told > 0L)
        AppOpenGuard.resetForTest()
        AppOpenGuard.sdkSuppress = { }
    }
}
