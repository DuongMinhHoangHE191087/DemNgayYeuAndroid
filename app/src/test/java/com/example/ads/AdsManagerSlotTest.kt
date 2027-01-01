package com.example.ads

import android.app.Activity
import com.example.monetization.AdPlacementPolicyGate
import com.example.shared.monetization.AdBlockReason
import com.example.shared.monetization.AdFormat
import com.example.shared.monetization.AdPlacementCatalog
import com.example.shared.monetization.RemoteAdPolicyConfig
import com.example.shared.monetization.RemoteAdScenario
import com.example.shared.monetization.SacredZone
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * AdsManagerImpl with a fake SDK: the shared rules decide first, and a refused slot never reaches the SDK.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AdsManagerSlotTest {

    private var now = 1_000_000L
    private val sessionStart = 0L
    private lateinit var gate: AdPlacementPolicyGate
    private lateinit var sdk: FakeAdsSdk
    private lateinit var consent: MutableStateFlow<Boolean>
    private lateinit var store: MemoryAdFreeStore
    private lateinit var activity: Activity

    private class MemoryAdFreeStore(var until: Long = 0L) : AdFreeWindowStore {
        override fun load() = until
        override fun save(untilMs: Long) { until = untilMs }
    }

    private val allUnits = AdUnitLookup { _, _ -> true }
    private val everythingOn = RemoteAdPolicyConfig(
        interstitialEnabled = true, rewardedEnabled = true, appOpenEnabled = true,
        collapsibleEnabled = true, rectEnabled = true, nativeEnabled = true, rewardedInterstitialEnabled = true,
    )

    @Before
    fun setUp() {
        AppOpenGuard.resetForTest()
        AppOpenGuard.sdkSuppress = { }
        sdk = FakeAdsSdk()
        consent = MutableStateFlow(true)
        store = MemoryAdFreeStore()
        activity = Robolectric.buildActivity(Activity::class.java).create().start().resume().get()
        gate = AdPlacementPolicyGate { sessionStart }
    }

    @After
    fun tearDown() {
        AppOpenGuard.resetForTest()
    }

    private fun manager(units: AdUnitLookup = allUnits): AdsManagerImpl =
        AdsManagerImpl(
            adPolicyGate = gate,
            clock = { now },
            sdk = sdk,
            units = units,
            consent = consent,
            adFreeStore = store,
            postDelayed = { _, task -> task() },
        ).also { it.onActivityStarted(activity) }

    private fun AdsManagerImpl.afterMemorySaved(): Int {
        var calls = 0
        showAfterMemorySaved { calls++ }
        return calls
    }

    // --- thiếu khoá thì chỉ banner bật; luật từ chối thì không gọi SDK ---

    @Test
    fun missingKeysShowOnlyTheBanner() {
        val m = manager()
        assertTrue(m.decide(AdPlacementCatalog.BN_DEFAULT).allowed)
        listOf(
            AdPlacementCatalog.BN_COLLAPSIBLE, AdPlacementCatalog.RECT_SETTINGS, AdPlacementCatalog.NT_MEMORIES,
            AdPlacementCatalog.FULL_DEFAULT, AdPlacementCatalog.RWI_DEFAULT, AdPlacementCatalog.FULL_SPLASH,
            AdPlacementCatalog.FULL_RESUME,
        ).forEach {
            val d = m.decide(it)
            assertFalse("$it must be off by default", d.allowed)
            assertEquals(AdBlockReason.REMOTE_DISABLED, d.blockReason)
        }
        val gift = m.decide(AdPlacementCatalog.GIFT_ADFREE, userInitiated = true)
        assertFalse(gift.allowed)
        assertEquals(AdBlockReason.REMOTE_DISABLED, gift.blockReason)
    }

    @Test
    fun withDefaultPolicyNoFullScreenFlowTouchesTheSdk() {
        sdk.loaded += listOf("full_default", "rwi_default", "gift_adfree", "full_resume", "full_splash")
        now = 10_000_000L
        val m = manager()
        assertEquals(1, m.afterMemorySaved())
        m.showInterstitial(activity) { }
        var granted: Boolean? = null
        m.showRewardedAdFree { granted = it }
        m.onActivityStopped(activity)
        m.onActivityStarted(activity)
        assertEquals(false, granted)
        assertTrue("SDK must not be called: ${sdk.calls}", sdk.calls.isEmpty())
    }

    @Test
    fun unknownPlacementIsRefused() {
        val d = manager().decide("bn_pose_library")
        assertFalse(d.allowed)
    }

    @Test
    fun missingAdUnitMeansNoSlotAndNoSdkCall() {
        gate.updateRemoteAdPolicy(everythingOn)
        sdk.loaded += "full_default"
        val m = manager(units = AdUnitLookup.None)
        assertEquals(AdBlockReason.NO_AD_UNIT, m.decide(AdPlacementCatalog.FULL_DEFAULT).blockReason)
        assertEquals(1, m.afterMemorySaved())
        assertTrue(sdk.calls.isEmpty())
    }

    @Test
    fun missingConsentNeverReachesTheSdk() {
        gate.updateRemoteAdPolicy(everythingOn)
        consent.value = false
        sdk.loaded += "full_default"
        val m = manager()
        assertEquals(1, m.afterMemorySaved())
        assertTrue(sdk.calls.isEmpty())
    }

    @Test
    fun sacredZoneBlocksEveryFormatAndTheSdk() {
        gate.updateRemoteAdPolicy(everythingOn)
        sdk.loaded += listOf("full_default", "rwi_default", "gift_adfree")
        val m = manager()
        m.enterSacredZone(SacredZone.PAYWALL)
        AdPlacementCatalog.ALL.forEach {
            val d = m.decide(it.key, userInitiated = true)
            assertEquals("${it.key}", AdBlockReason.SACRED_ZONE, d.blockReason)
        }
        assertEquals(1, m.afterMemorySaved())
        var granted: Boolean? = null
        m.showRewardedAdFree { granted = it }
        assertEquals(false, granted)
        assertTrue(sdk.calls.isEmpty())
        m.exitSacredZone(SacredZone.PAYWALL)
        assertTrue(m.decide(AdPlacementCatalog.RECT_SETTINGS).allowed)
    }

    @Test
    fun vipSeesNoAdsAndTheSdkIsNotCalled() {
        gate.updateRemoteAdPolicy(everythingOn)
        sdk.loaded += listOf("full_default", "rwi_default")
        val m = manager()
        m.setVipStatus(true)
        assertEquals(AdBlockReason.VIP_USER, m.decide(AdPlacementCatalog.BN_DEFAULT).blockReason)
        assertEquals(1, m.afterMemorySaved())
        assertTrue(sdk.calls.isEmpty())
    }

    // --- cho phép thì gọi đúng placement ---

    @Test
    fun interstitialRunsAfterMemorySavedWhenRulesAllow() {
        gate.updateRemoteAdPolicy(everythingOn.copy(rewardedInterstitialEnabled = false))
        sdk.loaded += "full_default"
        val m = manager()
        var done = 0
        m.showAfterMemorySaved { done++ }
        assertEquals(listOf("showInterstitial:full_default"), sdk.calls)
        assertEquals("onDone waits for the ad to close", 0, done)
        sdk.finishShownAd()
        assertEquals(1, done)
    }

    @Test
    fun rewardedInterstitialIsTriedBeforeInterstitialAndNeverBoth() {
        gate.updateRemoteAdPolicy(everythingOn)
        sdk.loaded += listOf("full_default", "rwi_default")
        val m = manager()
        m.showAfterMemorySaved { }
        assertEquals(listOf("showRewarded:rwi_default"), sdk.calls)
        sdk.finishShownAd(rewarded = true)
    }

    @Test
    fun rewardedInterstitialGivesOneHourWithoutAdsOnlyWhenTheRewardIsEarned() {
        gate.updateRemoteAdPolicy(everythingOn)
        sdk.loaded += "rwi_default"
        val m = manager()
        m.showAfterMemorySaved { }
        sdk.finishShownAd(rewarded = false)
        assertEquals("closed early: no reward", 0L, gate.sessionState.value.rewardedAdFreeUntilMs)

        now += 3_600_000L
        m.showAfterMemorySaved { }
        val shownAt = now
        sdk.finishShownAd(rewarded = true)
        assertEquals(shownAt + 3_600_000L, gate.sessionState.value.rewardedAdFreeUntilMs)
        assertEquals("the window survives a restart", shownAt + 3_600_000L, store.until)
    }

    @Test
    fun rewardedInterstitialNeverShortensALongerAdFreeWindow() {
        gate.updateRemoteAdPolicy(everythingOn)
        sdk.loaded += "rwi_default"
        val m = manager()
        m.showAfterMemorySaved { }
        val longWindow = now + 24 * 3_600_000L
        gate.restoreRewardedAdFreeUntil(longWindow)
        sdk.finishShownAd(rewarded = true)
        assertEquals(longWindow, gate.sessionState.value.rewardedAdFreeUntilMs)
    }

    @Test
    fun plainInterstitialGivesNoReward() {
        gate.updateRemoteAdPolicy(everythingOn.copy(rewardedInterstitialEnabled = false))
        sdk.loaded += "full_default"
        val m = manager()
        m.showAfterMemorySaved { }
        sdk.finishShownAd()
        assertEquals(0L, gate.sessionState.value.rewardedAdFreeUntilMs)
    }

    @Test
    fun interstitialIsUsedWhenRewardedInterstitialIsNotLoaded() {
        gate.updateRemoteAdPolicy(everythingOn)
        sdk.loaded += "full_default"
        val m = manager()
        m.showAfterMemorySaved { }
        assertEquals(listOf("showInterstitial:full_default"), sdk.calls)
    }

    @Test
    fun adNotLoadedYetIsLoadedForNextTimeAndTheUserIsNotBlocked() {
        gate.updateRemoteAdPolicy(everythingOn)
        val m = manager()
        assertEquals(1, m.afterMemorySaved())
        assertEquals(listOf("loadRewarded:rwi_default", "loadInterstitial:full_default"), sdk.calls)
    }

    @Test
    fun sharedCooldownStopsASecondFullScreenAdRightAfter() {
        gate.updateRemoteAdPolicy(everythingOn.copy(rewardedInterstitialEnabled = false))
        sdk.loaded += "full_default"
        val m = manager()
        m.showAfterMemorySaved { }
        sdk.finishShownAd()
        sdk.calls.clear()
        now += 60_000L
        assertEquals(1, m.afterMemorySaved())
        assertTrue("cooldown must hold: ${sdk.calls}", sdk.calls.none { it.startsWith("show") })
        now += 61_000L
        m.showAfterMemorySaved { }
        assertTrue(sdk.calls.contains("showInterstitial:full_default"))
    }

    @Test
    fun sdkRefusingToShowStillCallsOnDoneOnce() {
        gate.updateRemoteAdPolicy(everythingOn.copy(rewardedInterstitialEnabled = false))
        sdk.loaded += "full_default"
        sdk.showReturns = false
        val m = manager()
        assertEquals(1, m.afterMemorySaved())
    }

    @Test
    fun showFailureCallsOnDoneOnce() {
        gate.updateRemoteAdPolicy(everythingOn.copy(rewardedInterstitialEnabled = false))
        sdk.loaded += "full_default"
        val m = manager()
        var done = 0
        m.showAfterMemorySaved { done++ }
        sdk.lastShowCb?.onAdShowFail(null, null, null, "boom")
        sdk.lastShowCb?.onAdDismissed(null, null, null)
        assertEquals(1, done)
    }

    // --- rewarded tự bấm: tắt quảng cáo 24 giờ ---

    @Test
    fun rewardedAdFreeGrantsTheWindowAndSavesIt() {
        gate.updateRemoteAdPolicy(everythingOn)
        sdk.loaded += "gift_adfree"
        val m = manager()
        var granted: Boolean? = null
        m.showRewardedAdFree { granted = it }
        assertEquals(listOf("showRewarded:gift_adfree"), sdk.calls)
        sdk.finishShownAd(rewarded = true)
        assertEquals(true, granted)
        val expectedUntil = now + 24 * 3_600_000L
        assertEquals(expectedUntil, gate.sessionState.value.rewardedAdFreeUntilMs)
        assertEquals(expectedUntil, store.until)
        assertEquals(AdBlockReason.REWARDED_AD_FREE_ACTIVE, m.decide(AdPlacementCatalog.BN_DEFAULT).blockReason)
    }

    @Test
    fun rewardedDismissedWithoutRewardGivesNothing() {
        gate.updateRemoteAdPolicy(everythingOn)
        sdk.loaded += "gift_adfree"
        val m = manager()
        var granted: Boolean? = null
        m.showRewardedAdFree { granted = it }
        sdk.finishShownAd(rewarded = false)
        assertEquals(false, granted)
        assertEquals(0L, gate.sessionState.value.rewardedAdFreeUntilMs)
        assertTrue(m.decide(AdPlacementCatalog.BN_DEFAULT).allowed)
    }

    @Test
    fun rewardedNotLoadedStartsLoadingAndReportsFalse() {
        gate.updateRemoteAdPolicy(everythingOn)
        val m = manager()
        var granted: Boolean? = null
        m.showRewardedAdFree { granted = it }
        assertEquals(false, granted)
        assertEquals(listOf("loadRewarded:gift_adfree"), sdk.calls)
    }

    @Test
    fun adFreeWindowSurvivesARestart() {
        store.until = now + 3_600_000L
        val m = manager()
        assertEquals(AdBlockReason.REWARDED_AD_FREE_ACTIVE, m.decide(AdPlacementCatalog.BN_DEFAULT).blockReason)
        now += 3_600_001L
        assertTrue(m.decide(AdPlacementCatalog.BN_DEFAULT).allowed)
    }

    @Test
    fun expiredStoredWindowIsIgnored() {
        store.until = now - 1L
        assertTrue(manager().decide(AdPlacementCatalog.BN_DEFAULT).allowed)
    }

    // --- app open: app tự gọi, không bao giờ tự bật ---

    private fun AdsManagerImpl.goBackgroundAndReturn() {
        onActivityStopped(activity)
        onActivityStarted(activity)
    }

    @Test
    fun appOpenOnReturnShowsOnlyWhenSwitchedOnAndLoaded() {
        sdk.loaded += "full_resume"
        val m = manager()
        m.goBackgroundAndReturn()
        assertTrue("off by default: ${sdk.calls}", sdk.calls.isEmpty())

        gate.updateRemoteAdPolicy(everythingOn)
        m.goBackgroundAndReturn()
        assertEquals(listOf("showOpenAd:full_resume"), sdk.calls)
    }

    @Test
    fun firstStartAfterLaunchIsNotAReturnFromBackground() {
        gate.updateRemoteAdPolicy(everythingOn)
        sdk.loaded += "full_resume"
        manager()
        assertTrue(sdk.calls.isEmpty())
    }

    @Test
    fun appOpenNotLoadedYetOnlyLoads() {
        gate.updateRemoteAdPolicy(everythingOn)
        val m = manager()
        m.goBackgroundAndReturn()
        assertEquals(listOf("loadOpenAd:full_resume"), sdk.calls)
    }

    @Test
    fun coldStartAppOpenShowsWhenItLoadsInTime() {
        gate.updateRemoteAdPolicy(everythingOn)
        sdk.openAdLoadsAtOnce = true
        val m = manager()
        m.onColdStartConsentAnswered()
        assertEquals(listOf("loadOpenAd:full_splash", "showOpenAd:full_splash"), sdk.calls)
        m.onColdStartConsentAnswered()
        assertEquals("once per process", 2, sdk.calls.size)
    }

    @Test
    fun coldStartAppOpenGivesUpWhenItLoadsTooLate() {
        gate.updateRemoteAdPolicy(everythingOn)
        val m = manager()
        m.onColdStartConsentAnswered()
        assertEquals("loaded once, never shown late", listOf("loadOpenAd:full_splash"), sdk.calls)
    }

    @Test
    fun coldStartAppOpenRespectsASacredZoneEnteredWhileLoading() {
        gate.updateRemoteAdPolicy(everythingOn)
        lateinit var m: AdsManagerImpl
        m = AdsManagerImpl(
            adPolicyGate = gate, clock = { now }, sdk = sdk, units = allUnits, consent = consent, adFreeStore = store,
            postDelayed = { _, task -> m.enterSacredZone(SacredZone.PAYWALL); sdk.loaded += "full_splash"; task() },
        )
        m.onActivityStarted(activity)
        m.onColdStartConsentAnswered()
        assertEquals(listOf("loadOpenAd:full_splash"), sdk.calls)
    }

    @Test
    fun coldStartAppOpenIsOffByDefault() {
        sdk.openAdLoadsAtOnce = true
        manager().onColdStartConsentAnswered()
        assertTrue(sdk.calls.isEmpty())
    }

    @Test
    fun appOpenIsSkippedAfterAnExternalFlowOnceOnly() {
        gate.updateRemoteAdPolicy(everythingOn)
        sdk.loaded += "full_resume"
        val m = manager()
        AppOpenGuard.beforeExternalFlow(now)
        m.goBackgroundAndReturn()
        assertTrue("share/picker/billing return must not show an open ad: ${sdk.calls}", sdk.calls.isEmpty())
        m.goBackgroundAndReturn()
        assertEquals(listOf("showOpenAd:full_resume"), sdk.calls)
    }

    @Test
    fun appOpenIsSkippedWhilePaywallSuppressesIt() {
        gate.updateRemoteAdPolicy(everythingOn)
        sdk.loaded += "full_resume"
        val m = manager()
        m.setAppOpenAdSuppressed(true)
        m.goBackgroundAndReturn()
        assertTrue(sdk.calls.isEmpty())
        m.setAppOpenAdSuppressed(false)
        m.goBackgroundAndReturn()
        assertEquals(listOf("showOpenAd:full_resume"), sdk.calls)
    }

    @Test
    fun appOpenIsSkippedWhileAnotherFullScreenAdIsBusy() {
        gate.updateRemoteAdPolicy(everythingOn)
        sdk.loaded += "full_resume"
        sdk.busy = true
        manager().goBackgroundAndReturn()
        assertTrue(sdk.calls.isEmpty())
    }

    @Test
    fun appOpenAndInterstitialShareTheCooldown() {
        gate.updateRemoteAdPolicy(everythingOn.copy(rewardedInterstitialEnabled = false))
        sdk.loaded += listOf("full_resume", "full_default")
        val m = manager()
        m.goBackgroundAndReturn()
        sdk.finishShownAd()
        sdk.calls.clear()
        m.showAfterMemorySaved { }
        assertTrue("interstitial right after an app open must wait: ${sdk.calls}", sdk.calls.none { it.startsWith("show") })
    }

    @Test
    fun appOpenNeverShowsDuringWarmup() {
        gate.updateRemoteAdPolicy(everythingOn)
        sdk.loaded += "full_resume"
        now = 30_000L
        manager().goBackgroundAndReturn()
        assertTrue(sdk.calls.isEmpty())
    }

    // --- loại mới: chỉ phán quyết, view gọi SDK sau khi luật cho phép ---

    @Test
    fun rectNativeAndCollapsibleFollowTheirOwnSwitchesAndUnits() {
        val m = manager()
        gate.updateRemoteAdPolicy(everythingOn.copy(rectEnabled = false))
        assertEquals(AdBlockReason.REMOTE_DISABLED, m.decide(AdPlacementCatalog.RECT_SETTINGS).blockReason)
        assertTrue(m.decide(AdPlacementCatalog.NT_MEMORIES).allowed)
        assertTrue(m.decide(AdPlacementCatalog.BN_COLLAPSIBLE).allowed)
        val noNative = manager(units = AdUnitLookup { f, _ -> f != AdFormat.NATIVE })
        assertEquals(AdBlockReason.NO_AD_UNIT, noNative.decide(AdPlacementCatalog.NT_MEMORIES).blockReason)
    }

    @Test
    fun scenarioCanSwitchOffOnePlacementOnly() {
        gate.updateRemoteAdPolicy(everythingOn)
        gate.updateAdScenario(
            RemoteAdScenario(
                mapOf("rect_settings" to com.example.shared.monetization.AdPlacementScenario(AdFormat.RECT, enabled = false)),
            ),
        )
        val m = manager()
        assertEquals(AdBlockReason.PLACEMENT_DISABLED, m.decide(AdPlacementCatalog.RECT_SETTINGS).blockReason)
        assertTrue(m.decide(AdPlacementCatalog.NT_MEMORIES).allowed)
    }
}
