package com.example.shared.monetization

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Ma trận luật 8 slot (hợp đồng chung mục 2): mỗi điều kiện sai thì không hiện, thiếu khoá thì chỉ banner,
 * SacredZone áp cho mọi loại, rwi và interstitial không cùng lượt, interstitial/rwi/app open dùng chung trần.
 */
class AdSlotRulesTest {

    private val now = 400_000L

    /** Đủ điều kiện: có consent, không Pro, phiên đã qua warmup, không vùng cấm. */
    private fun readyState(vararg zones: SacredZone) = AdSessionState(
        isVip = false,
        hasConsent = true,
        sessionStartedAtMs = 0L,
        activeSacredZones = zones.toSet(),
    )

    private val allOn = RemoteAdPolicyConfig(
        bannerEnabled = true,
        appOpenEnabled = true,
        interstitialEnabled = true,
        rewardedEnabled = true,
        collapsibleEnabled = true,
        rectEnabled = true,
        nativeEnabled = true,
        rewardedInterstitialEnabled = true,
    )

    private fun request(
        format: AdFormat,
        placement: String = placementOf(format),
        hasUnit: Boolean = true,
        userInitiated: Boolean = false,
        roll: Int = 0,
        usage: AdPlacementUsage = AdPlacementUsage(),
        skipsWarmup: Boolean = false,
    ) = AdSlotRequest(format, placement, hasUnit, userInitiated, roll, usage, skipsWarmup)

    private fun placementOf(format: AdFormat) = when (format) {
        AdFormat.BANNER -> "bn_default"
        AdFormat.BANNER_COLLAPSIBLE -> "bn_collapsible"
        AdFormat.RECT -> "rect_settings"
        AdFormat.NATIVE -> "nt_memories"
        AdFormat.INTERSTITIAL -> "full_default"
        AdFormat.REWARDED -> "gift_adfree"
        AdFormat.REWARDED_INTERSTITIAL -> "rwi_default"
        AdFormat.APP_OPEN -> "full_resume"
    }

    private fun decide(
        req: AdSlotRequest,
        state: AdSessionState = readyState(),
        cfg: RemoteAdPolicyConfig = allOn,
        scenario: RemoteAdScenario = RemoteAdScenario(),
        at: Long = now,
        android: Boolean = true,
    ) = AdPlacementPolicy.evaluateSlot(req, state, at, cfg, scenario, android)

    @Test
    fun everyFormatShowsWhenAllConditionsHold() {
        AdFormat.entries.forEach { f ->
            assertTrue(decide(request(f)).allowed, "format $f should show")
        }
    }

    // --- mỗi điều kiện sai thì không hiện ---

    @Test
    fun platformDisabledBlocksEveryFormat() {
        val cfg = allOn.copy(androidAdsEnabled = false)
        AdFormat.entries.forEach { f ->
            val d = decide(request(f, userInitiated = true), cfg = cfg)
            assertFalse(d.allowed, "format $f")
            assertEquals(AdBlockReason.REMOTE_DISABLED, d.blockReason)
        }
        assertTrue(decide(request(AdFormat.BANNER), cfg = cfg, android = false).allowed)
    }

    @Test
    fun missingConsentBlocksEveryFormat() {
        val state = readyState().copy(hasConsent = false)
        AdFormat.entries.forEach { f ->
            val d = decide(request(f, userInitiated = true), state = state)
            assertFalse(d.allowed, "format $f")
            assertEquals(AdBlockReason.NO_CONSENT, d.blockReason)
        }
    }

    @Test
    fun missingAdUnitBlocksEveryFormat() {
        AdFormat.entries.forEach { f ->
            val d = decide(request(f, hasUnit = false))
            assertFalse(d.allowed, "format $f")
            assertEquals(AdBlockReason.NO_AD_UNIT, d.blockReason)
        }
    }

    @Test
    fun formatSwitchOffBlocksThatFormatOnly() {
        AdFormat.entries.forEach { f ->
            val cfg = when (f) {
                AdFormat.BANNER -> allOn.copy(bannerEnabled = false)
                AdFormat.BANNER_COLLAPSIBLE -> allOn.copy(collapsibleEnabled = false)
                AdFormat.RECT -> allOn.copy(rectEnabled = false)
                AdFormat.NATIVE -> allOn.copy(nativeEnabled = false)
                AdFormat.INTERSTITIAL -> allOn.copy(interstitialEnabled = false)
                AdFormat.REWARDED -> allOn.copy(rewardedEnabled = false)
                AdFormat.REWARDED_INTERSTITIAL -> allOn.copy(rewardedInterstitialEnabled = false)
                AdFormat.APP_OPEN -> allOn.copy(appOpenEnabled = false)
            }
            val d = decide(request(f), cfg = cfg)
            assertFalse(d.allowed, "format $f")
            assertEquals(AdBlockReason.REMOTE_DISABLED, d.blockReason)
            AdFormat.entries.filter { it != f && !it.forcesFullScreen }.forEach { other ->
                assertTrue(decide(request(other), cfg = cfg).allowed, "$other must stay on when only $f is off")
            }
        }
    }

    @Test
    fun placementDisabledInScenarioBlocksOnlyThatPlacement() {
        val scenario = RemoteAdScenario(
            mapOf("rect_settings" to AdPlacementScenario(format = AdFormat.RECT, enabled = false)),
        )
        val blocked = decide(request(AdFormat.RECT), scenario = scenario)
        assertFalse(blocked.allowed)
        assertEquals(AdBlockReason.PLACEMENT_DISABLED, blocked.blockReason)
        assertTrue(decide(request(AdFormat.RECT, placement = "rect_other"), scenario = scenario).allowed)
    }

    @Test
    fun scenarioEntryWithDifferentFormatIsIgnored() {
        val scenario = RemoteAdScenario(
            mapOf("rect_settings" to AdPlacementScenario(format = AdFormat.NATIVE, enabled = false)),
        )
        assertTrue(decide(request(AdFormat.RECT), scenario = scenario).allowed)
    }

    @Test
    fun proUserSeesNoAdsExceptUserInitiatedRewarded() {
        val state = readyState().copy(isVip = true)
        AdFormat.entries.forEach { f ->
            val d = decide(request(f), state = state)
            if (f == AdFormat.REWARDED) return@forEach
            assertFalse(d.allowed, "format $f")
            assertEquals(AdBlockReason.VIP_USER, d.blockReason)
        }
        assertTrue(decide(request(AdFormat.REWARDED, userInitiated = true), state = state).allowed)
        assertFalse(decide(request(AdFormat.REWARDED, userInitiated = false), state = state).allowed)
    }

    @Test
    fun rewardedInterstitialNeverShowsToPro() {
        val state = readyState().copy(isVip = true)
        val d = decide(request(AdFormat.REWARDED_INTERSTITIAL, userInitiated = true), state = state)
        assertFalse(d.allowed)
        assertEquals(AdBlockReason.VIP_USER, d.blockReason)
    }

    @Test
    fun adFreeWindowBlocksAllButUserInitiatedRewarded() {
        val state = readyState().copy(rewardedAdFreeUntilMs = now + 1_000L)
        AdFormat.entries.filter { it != AdFormat.REWARDED }.forEach { f ->
            val d = decide(request(f), state = state)
            assertFalse(d.allowed, "format $f")
            assertEquals(AdBlockReason.REWARDED_AD_FREE_ACTIVE, d.blockReason)
        }
        assertTrue(decide(request(AdFormat.REWARDED, userInitiated = true), state = state).allowed)
        assertTrue(decide(request(AdFormat.BANNER), state = state, at = now + 1_001L).allowed)
    }

    // --- SacredZone áp cho mọi loại ---

    @Test
    fun sacredZoneBlocksEveryFormatIncludingUserInitiatedRewarded() {
        SacredZone.entries.forEach { zone ->
            AdFormat.entries.forEach { f ->
                val d = decide(request(f, userInitiated = true), state = readyState(zone))
                assertFalse(d.allowed, "format $f in $zone")
                assertEquals(AdBlockReason.SACRED_ZONE, d.blockReason)
            }
        }
    }

    @Test
    fun celebrationDayBlocksEveryFormat() {
        val state = readyState().copy(isCelebrationDay = true)
        AdFormat.entries.forEach { f ->
            assertEquals(AdBlockReason.SACRED_ZONE, decide(request(f, userInitiated = true), state = state).blockReason)
        }
    }

    // --- loại ép toàn màn hình: warmup, cooldown chung, trần chung ---

    @Test
    fun forcedFormatsWaitForWarmup() {
        listOf(AdFormat.INTERSTITIAL, AdFormat.REWARDED_INTERSTITIAL, AdFormat.APP_OPEN).forEach { f ->
            val d = decide(request(f), at = 59_999L)
            assertEquals(AdBlockReason.WARMUP_ACTIVE, d.blockReason, "format $f")
            assertTrue(decide(request(f), at = 60_000L).allowed, "format $f after warmup")
        }
        assertTrue(decide(request(AdFormat.BANNER), at = 1L).allowed)
        assertTrue(decide(request(AdFormat.RECT), at = 1L).allowed)
        assertTrue(decide(request(AdFormat.REWARDED, userInitiated = true), at = 1L).allowed)
    }

    @Test
    fun splashSlotMayBypassWarmupButNotTheSharedCap() {
        assertTrue(decide(request(AdFormat.APP_OPEN, placement = "full_splash", skipsWarmup = true), at = 1_000L).allowed)
        val capped = readyState().copy(interstitialsShownThisSession = 3, lastInterstitialShownAtMs = 1L)
        assertEquals(
            AdBlockReason.SESSION_CAP_REACHED,
            decide(request(AdFormat.APP_OPEN, placement = "full_splash", skipsWarmup = true), state = capped, at = 1_000L).blockReason,
        )
    }

    @Test
    fun sharedCooldownBlocksTheOtherForcedFormats() {
        val afterAppOpen = AdPlacementPolicy.recordFullScreenShown(readyState(), now)
        listOf(AdFormat.INTERSTITIAL, AdFormat.REWARDED_INTERSTITIAL, AdFormat.APP_OPEN).forEach { f ->
            val d = decide(request(f), state = afterAppOpen, at = now + 119_999L)
            assertEquals(AdBlockReason.COOLDOWN_ACTIVE, d.blockReason, "format $f")
            assertTrue(decide(request(f), state = afterAppOpen, at = now + 120_000L).allowed, "format $f after cooldown")
        }
    }

    @Test
    fun userInitiatedRewardedIgnoresTheSharedCooldownAndCap() {
        val state = readyState().copy(interstitialsShownThisSession = 3, lastInterstitialShownAtMs = now)
        assertTrue(decide(request(AdFormat.REWARDED, userInitiated = true), state = state).allowed)
    }

    @Test
    fun sharedSessionCapCountsEveryForcedFormat() {
        var state = readyState()
        var t = now
        repeat(3) {
            state = AdPlacementPolicy.recordFullScreenShown(state, t)
            t += 200_000L
        }
        listOf(AdFormat.INTERSTITIAL, AdFormat.REWARDED_INTERSTITIAL, AdFormat.APP_OPEN).forEach { f ->
            assertEquals(AdBlockReason.SESSION_CAP_REACHED, decide(request(f), state = state, at = t).blockReason, "format $f")
        }
        assertTrue(decide(request(AdFormat.BANNER), state = state, at = t).allowed)
    }

    @Test
    fun recordInterstitialShownIsTheSameCounterAsFullScreen() {
        val a = AdPlacementPolicy.recordInterstitialShown(readyState(), now)
        val b = AdPlacementPolicy.recordFullScreenShown(readyState(), now)
        assertEquals(a, b)
    }

    @Test
    fun clampedPolicyCapAppliesToSharedCap() {
        val cfg = allOn.copy(maxInterstitialsPerSession = 0)
        assertEquals(AdBlockReason.SESSION_CAP_REACHED, decide(request(AdFormat.APP_OPEN), cfg = cfg).blockReason)
    }

    // --- rwi và interstitial không cùng lượt ---

    @Test
    fun rewardedInterstitialIsTriedBeforeInterstitial() {
        val rwi = decide(request(AdFormat.REWARDED_INTERSTITIAL))
        val full = decide(request(AdFormat.INTERSTITIAL))
        assertEquals(AdFormat.REWARDED_INTERSTITIAL, AdPlacementPolicy.chooseFullScreen(rwi, rwiReady = true, interstitial = full))
    }

    @Test
    fun interstitialIsUsedOnlyWhenRewardedInterstitialIsNotReady() {
        val rwi = decide(request(AdFormat.REWARDED_INTERSTITIAL))
        val full = decide(request(AdFormat.INTERSTITIAL))
        assertEquals(AdFormat.INTERSTITIAL, AdPlacementPolicy.chooseFullScreen(rwi, rwiReady = false, interstitial = full))
    }

    @Test
    fun interstitialIsUsedWhenRewardedInterstitialIsRefusedByRules() {
        val proState = readyState().copy(isVip = true)
        val rwi = decide(request(AdFormat.REWARDED_INTERSTITIAL), state = proState)
        val full = decide(request(AdFormat.INTERSTITIAL), cfg = allOn.copy(rewardedInterstitialEnabled = false))
        assertFalse(rwi.allowed)
        assertEquals(AdFormat.INTERSTITIAL, AdPlacementPolicy.chooseFullScreen(rwi, rwiReady = true, interstitial = full))
    }

    @Test
    fun noFullScreenWhenBothAreRefused() {
        val refused = AdDecision(allowed = false, blockReason = AdBlockReason.SACRED_ZONE)
        assertNull(AdPlacementPolicy.chooseFullScreen(refused, rwiReady = true, interstitial = refused))
        val ok = AdDecision(allowed = true)
        assertNull(AdPlacementPolicy.chooseFullScreen(ok, rwiReady = false, interstitial = refused))
    }

    // --- thiếu khoá thì chỉ banner bật ---

    @Test
    fun missingKeysEnableOnlyBanner() {
        val defaults = RemoteAdPolicyConfig()
        AdFormat.entries.forEach { f ->
            assertEquals(f == AdFormat.BANNER, defaults.isFormatEnabled(f), "default switch for $f")
        }
        AdFormat.entries.forEach { f ->
            val d = decide(request(f), cfg = defaults)
            assertEquals(f == AdFormat.BANNER, d.allowed, "format $f with default policy")
        }
    }

    @Test
    fun legacyEvaluateNoLongerShowsInterstitialOrAppOpenByDefault() {
        val s = readyState()
        assertFalse(AdPlacementPolicy.evaluate(AdPlacementType.INTERSTITIAL, s, now).allowed)
        assertFalse(AdPlacementPolicy.evaluate(AdPlacementType.APP_OPEN, s, now).allowed)
        assertTrue(AdPlacementPolicy.evaluate(AdPlacementType.BANNER, s, now).allowed)
        assertTrue(AdPlacementPolicy.evaluate(AdPlacementType.INTERSTITIAL, s, now, allOn).allowed)
    }

    // --- giới hạn riêng của vị trí và tỉ lệ ---

    private fun scenarioFor(placement: String, format: AdFormat, entry: AdPlacementScenario.() -> AdPlacementScenario) =
        RemoteAdScenario(mapOf(placement to AdPlacementScenario(format = format).entry()))

    @Test
    fun placementCooldownSessionAndDailyCapsApply() {
        val cooldown = scenarioFor("rwi_default", AdFormat.REWARDED_INTERSTITIAL) { copy(cooldownSec = 300) }
        val used = AdPlacementUsage(lastShownAtMs = now - 100_000L, shownThisSession = 1)
        assertEquals(
            AdBlockReason.PLACEMENT_LIMIT,
            decide(request(AdFormat.REWARDED_INTERSTITIAL, usage = used), scenario = cooldown).blockReason,
        )
        val cooled = AdPlacementUsage(lastShownAtMs = now - 301_000L, shownThisSession = 1)
        assertTrue(decide(request(AdFormat.REWARDED_INTERSTITIAL, usage = cooled), scenario = cooldown).allowed)

        val session = scenarioFor("rect_settings", AdFormat.RECT) { copy(sessionCap = 2) }
        assertFalse(decide(request(AdFormat.RECT, usage = AdPlacementUsage(shownThisSession = 2)), scenario = session).allowed)
        assertTrue(decide(request(AdFormat.RECT, usage = AdPlacementUsage(shownThisSession = 1)), scenario = session).allowed)

        val daily = scenarioFor("rect_settings", AdFormat.RECT) { copy(dailyCap = 5) }
        assertFalse(decide(request(AdFormat.RECT, usage = AdPlacementUsage(shownToday = 5)), scenario = daily).allowed)
    }

    @Test
    fun zeroLimitsMeanNoPlacementLimit() {
        val scenario = scenarioFor("rect_settings", AdFormat.RECT) { copy(cooldownSec = 0, sessionCap = 0, dailyCap = 0) }
        val heavy = AdPlacementUsage(lastShownAtMs = now, shownThisSession = 999, shownToday = 999)
        assertTrue(decide(request(AdFormat.RECT, usage = heavy), scenario = scenario).allowed)
    }

    @Test
    fun everyNShowsForcedFormatOnlyAtTheNthOpportunity() {
        val scenario = scenarioFor("full_default", AdFormat.INTERSTITIAL) { copy(everyN = 3) }
        (1..6).forEach { i ->
            val d = decide(request(AdFormat.INTERSTITIAL, usage = AdPlacementUsage(opportunityIndex = i)), scenario = scenario)
            assertEquals(i % 3 == 0, d.allowed, "opportunity $i")
        }
    }

    @Test
    fun showRateIsDecidedByTheRoll() {
        val scenario = scenarioFor("rect_settings", AdFormat.RECT) { copy(showRatePct = 40) }
        assertTrue(decide(request(AdFormat.RECT, roll = 39), scenario = scenario).allowed)
        val skipped = decide(request(AdFormat.RECT, roll = 40), scenario = scenario)
        assertFalse(skipped.allowed)
        assertEquals(AdBlockReason.RATE_SKIPPED, skipped.blockReason)
        val never = scenarioFor("rect_settings", AdFormat.RECT) { copy(showRatePct = 0) }
        assertFalse(decide(request(AdFormat.RECT, roll = 0), scenario = never).allowed)
        val always = scenarioFor("rect_settings", AdFormat.RECT) { copy(showRatePct = 100) }
        assertTrue(decide(request(AdFormat.RECT, roll = 99), scenario = always).allowed)
    }
}
