package com.example.ads

import com.example.shared.monetization.AdPlacementUsage

/** In-memory per-placement counters for the scenario limits (cooldownSec, sessionCap, dailyCap, everyN). Daily counts reset at the UTC day change and are not kept across process restarts. */
class AdUsageTracker(private val clock: () -> Long = { System.currentTimeMillis() }) {
    private class Counters {
        var lastShownAtMs = 0L
        var shownThisSession = 0
        var day = -1L
        var shownToday = 0
        var opportunities = 0
    }

    private val byPlacement = HashMap<String, Counters>()

    private fun today(): Long = clock() / DAY_MS

    @Synchronized
    private fun counters(placement: String): Counters = byPlacement.getOrPut(placement) { Counters() }.also {
        if (it.day != today()) {
            it.day = today()
            it.shownToday = 0
        }
    }

    /** Usage as the rules need it; [opportunity] is the 1-based opportunity number (call [nextOpportunity] first). */
    @Synchronized
    fun usage(placement: String, opportunity: Int = 1): AdPlacementUsage {
        val c = counters(placement)
        return AdPlacementUsage(c.lastShownAtMs, c.shownThisSession, c.shownToday, opportunity)
    }

    @Synchronized
    fun nextOpportunity(placement: String): Int = ++counters(placement).opportunities

    @Synchronized
    fun recordShown(placement: String) {
        val c = counters(placement)
        c.lastShownAtMs = clock()
        c.shownThisSession++
        c.shownToday++
    }

    private companion object {
        const val DAY_MS = 86_400_000L
    }
}
