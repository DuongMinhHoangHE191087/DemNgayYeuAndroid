package com.example.ads

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.app.plugin.ads.AdsGiftShowCb
import com.app.plugin.ads.AdsHelper
import com.app.plugin.ads.AdsShowCb
import com.app.plugin.consent.ConsentManager
import com.example.BuildConfig
import com.example.monetization.AdPlacementPolicyGate
import com.example.monetization.AdPolicyGate
import com.example.privacy.AppPrivacyCoordinator
import com.example.shared.monetization.AdBlockReason
import com.example.shared.monetization.AdDecision
import com.example.shared.monetization.AdFormat
import com.example.shared.monetization.AdPlacementCatalog
import com.example.shared.monetization.AdPlacementPolicy
import com.example.shared.monetization.AdSessionState
import com.example.shared.monetization.AdSlotRequest
import com.example.shared.monetization.SacredZone
import com.example.shared.sync.RemoteAdUnitsBundle
import com.example.shared.sync.RemoteAdUnitsPlatform
import com.example.shared.sync.RemoteAdUnitsResolver
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.random.Random

/**
 * Triển khai chuẩn production của [AdsManager] — Thread-safe, Lifecycle-aware & SacredZone-aware.
 *
 * Một hệ duy nhất: banner `bn_default` vẫn là AdView của Google (không đổi), mọi loại còn lại đi qua [AdsSdk]
 * (appplugin `AdsHelper`) và CHỈ sau khi luật 8 slot của `:shared` cho phép:
 *  - VIP -> chặn (trừ rewarded do người dùng tự bấm); SacredZone / ngày kỷ niệm -> không loại nào hiện.
 *  - Interstitial, rewarded interstitial, app open: chung warmup, cooldown và trần phiên; thiếu khoá công tắc thì TẮT.
 *  - App open do app tự gọi (SDK không tự hiện), bị chặn một lượt quanh chia sẻ, chọn ảnh, thanh toán, xin quyền.
 */
class AdsManagerImpl(
    private val adPolicyGate: AdPolicyGate = AdPlacementPolicyGate(),
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val sdk: AdsSdk = AppPluginAdsSdk,
    private val units: AdUnitLookup = AdUnitLookup.None,
    private val consent: StateFlow<Boolean> = AppPrivacyCoordinator.canRequestAds,
    private val adFreeStore: AdFreeWindowStore = AdFreeWindowStore.None,
    private val tracker: AdUsageTracker = AdUsageTracker(clock),
    private val postDelayed: (Long, () -> Unit) -> Unit = { ms, task -> Handler(Looper.getMainLooper()).postDelayed(task, ms) },
) : AdsManager,
    Application.ActivityLifecycleCallbacks {

    // ─── UMP Consent State ───────────────────────────────────────────────────
    override val canRequestAds: StateFlow<Boolean> get() = consent

    override val sessionState: StateFlow<AdSessionState> get() = adPolicyGate.sessionState

    /** Guards against initializing the SDK twice from the two consent paths. */
    private val sdkInitialized = AtomicBoolean(false)

    /** Cold-start app open is offered once per process, after the first consent answer. */
    private val coldStartHandled = AtomicBoolean(false)

    init {
        adPolicyGate.updateConsent(consent.value)
        restoreAdFreeWindow()
        // Consent withdrawn (or never granted): the rules refuse every slot from then on.
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            consent.collect { allowed -> adPolicyGate.updateConsent(allowed) }
        }
    }

    // ─── Trạng thái VIP ──────────────────────────────────────────────────────
    @Volatile private var isVipUser: Boolean = false

    @Volatile private var isAoaSuppressed: Boolean = false

    @Volatile private var currentActivity: Activity? = null

    private val _bannerAdUnitId = MutableStateFlow(
        RemoteAdUnitsResolver.resolveUnit(null, BuildConfig.ADMOB_BANNER_ID, BuildConfig.DEBUG)
    )
    override val bannerAdUnitId: StateFlow<String> = _bannerAdUnitId.asStateFlow()

    override fun updateRemoteAdUnits(bundle: RemoteAdUnitsBundle) {
        val resolved = RemoteAdUnitsResolver.resolveAndroid(
            bundle = bundle,
            fallback = RemoteAdUnitsPlatform(banner = BuildConfig.ADMOB_BANNER_ID),
            isDebugBuild = BuildConfig.DEBUG,
        )
        _bannerAdUnitId.value = resolved.banner.orEmpty()
    }

    private val testDeviceIds: List<String> = listOf(
        AdRequest.DEVICE_ID_EMULATOR,
    ) + BuildConfig.ADMOB_TEST_DEVICE_IDS.split(',').filter { it.isNotBlank() }

    // ─── Sacred Zone & Policy Controls ───────────────────────────────────────

    override fun enterSacredZone(zone: SacredZone) {
        adPolicyGate.enterSacredZone(zone)
    }

    override fun exitSacredZone(zone: SacredZone) {
        adPolicyGate.exitSacredZone(zone)
    }

    override fun setCelebrationDay(isCelebrationDay: Boolean) {
        adPolicyGate.setCelebrationDay(isCelebrationDay)
    }

    override fun isInSacredZone(): Boolean = adPolicyGate.isInSacredZone()

    // ─── Initialize & UMP Consent ─────────────────────────────────────────────

    override fun requestConsentAndInitialize(activity: Activity, onConsentCompleted: (canRequestAds: Boolean) -> Unit) {
        val appContext = activity.applicationContext
        AppPrivacyCoordinator.attach(appContext)
        val initialCanRequest = consent.value
        adPolicyGate.updateConsent(initialCanRequest)
        if (initialCanRequest) initialize(appContext)

        ConsentManager.request(activity) { _ ->
            AppPrivacyCoordinator.refresh()
            val canRequest = consent.value
            adPolicyGate.updateConsent(canRequest)
            if (canRequest) initialize(appContext)
            onColdStartConsentAnswered()
            onConsentCompleted(canRequest)
        }
    }

    /** The consent answer opens the cold-start slot, once per process. */
    internal fun onColdStartConsentAnswered() {
        if (coldStartHandled.compareAndSet(false, true)) showAppOpen(AdPlacementCatalog.FULL_SPLASH, waitTries = SPLASH_WAIT_TRIES)
    }

    override fun initialize(context: Context) {
        val allowed = consent.value
        adPolicyGate.updateConsent(allowed)
        if (!isEligible(isVipUser, allowed)) return
        if (!sdkInitialized.compareAndSet(false, true)) return

        applyTestDeviceIds(testDeviceIds)
        MobileAds.initialize(context) { }
    }

    // ─── VIP Status ──────────────────────────────────────────────────────────

    override fun setVipStatus(isVip: Boolean) {
        this.isVipUser = isVip
        adPolicyGate.updateVip(isVip)
        runCatching { AdsHelper.instance.setRemoveAds(if (isVip) 1 else 0) }
    }

    // ─── Luật 8 slot ─────────────────────────────────────────────────────────

    private fun hasUnit(format: AdFormat, placement: String): Boolean =
        if (format == AdFormat.BANNER) _bannerAdUnitId.value.isNotBlank() else units.has(format, placement)

    override fun decide(placement: String, userInitiated: Boolean, rateRoll: Int): AdDecision =
        decideAt(placement, userInitiated, rateRoll, tracker.usage(placement))

    private fun decideAt(placement: String, userInitiated: Boolean, rateRoll: Int, usage: com.example.shared.monetization.AdPlacementUsage): AdDecision {
        val format = AdPlacementCatalog.formatOf(placement)
            ?: return AdDecision(allowed = false, blockReason = AdBlockReason.NO_AD_UNIT)
        adPolicyGate.updateConsent(consent.value)
        val request = AdSlotRequest(
            format = format,
            placement = placement,
            hasAdUnit = hasUnit(format, placement),
            userInitiated = userInitiated,
            rateRoll = rateRoll,
            usage = usage,
            skipsWarmup = AdPlacementCatalog.skipsWarmup(placement),
        )
        return adPolicyGate.evaluateSlot(request, clock())
    }

    /** A full-screen opportunity: counts toward "every N" and draws one rate roll. */
    private fun decideOpportunity(placement: String): AdDecision =
        decideAt(placement, false, Random.nextInt(100), tracker.usage(placement, tracker.nextOpportunity(placement)))

    private fun markFullScreenShown(placement: String) {
        adPolicyGate.recordFullScreenShown(clock())
        tracker.recordShown(placement)
    }

    override fun nativeEveryN(placement: String): Int = AdPlacementCatalog.nativeEveryN(adPolicyGate.adScenario(), placement)

    override fun prepare(placement: String) {
        if (!decide(placement, userInitiated = true).allowedOrOnlyWarmup()) return
        when (AdPlacementCatalog.formatOf(placement)) {
            AdFormat.REWARDED, AdFormat.REWARDED_INTERSTITIAL -> sdk.loadRewarded(placement)
            AdFormat.INTERSTITIAL -> sdk.loadInterstitial(placement)
            AdFormat.APP_OPEN -> sdk.loadOpenAd(placement)
            else -> Unit
        }
    }

    /** Preload is harmless while only the session warmup or a cooldown holds the ad back; every other refusal means "do not load". */
    private fun AdDecision.allowedOrOnlyWarmup(): Boolean =
        allowed || blockReason == AdBlockReason.WARMUP_ACTIVE || blockReason == AdBlockReason.COOLDOWN_ACTIVE

    // ─── Toàn màn hình: interstitial và rewarded interstitial ────────────────

    override fun showInterstitial(activity: Activity, onAdDismissed: () -> Unit) {
        if (activity.isFinishing || activity.isDestroyed) {
            onAdDismissed()
            return
        }
        showFullScreen(allowRewardedInterstitial = false, onDone = onAdDismissed)
    }

    override fun showAfterMemorySaved(onDone: () -> Unit) {
        val activity = currentActivity
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onDone()
            return
        }
        showFullScreen(allowRewardedInterstitial = true, onDone = onDone)
    }

    private fun showFullScreen(allowRewardedInterstitial: Boolean, onDone: () -> Unit) {
        val once = Once(onDone)
        val rwiPlacement = AdPlacementCatalog.RWI_DEFAULT
        val fullPlacement = AdPlacementCatalog.FULL_DEFAULT
        val rwi = if (allowRewardedInterstitial) decideOpportunity(rwiPlacement) else AdDecision(false, AdBlockReason.REMOTE_DISABLED)
        val full = decideOpportunity(fullPlacement)
        val rwiReady = rwi.allowed && sdk.isLoaded(rwiPlacement)
        val chosen = AdPlacementPolicy.chooseFullScreen(rwi, rwiReady, full)
        val chosenIsLoaded = chosen == AdFormat.REWARDED_INTERSTITIAL || (chosen != null && sdk.isLoaded(fullPlacement))
        if (!chosenIsLoaded || sdk.isFullScreenBusy()) {
            if (rwi.allowed && !rwiReady) sdk.loadRewarded(rwiPlacement)
            if (full.allowed && !sdk.isLoaded(fullPlacement)) sdk.loadInterstitial(fullPlacement)
            once()
            return
        }
        val rewardedInterstitial = chosen == AdFormat.REWARDED_INTERSTITIAL
        val slot = if (rewardedInterstitial) rwiPlacement else fullPlacement
        val callback = fullScreenCallback(slot, once)
        isAoaSuppressed = true
        AppOpenGuard.beforeExternalFlow(clock())
        val started = if (rewardedInterstitial) sdk.showRewarded(slot, callback) else sdk.showInterstitial(slot, callback)
        if (!started) {
            isAoaSuppressed = false
            if (rewardedInterstitial) sdk.loadRewarded(slot) else sdk.loadInterstitial(slot)
            once()
        }
    }

    private fun fullScreenCallback(slot: String, once: Once) = object : AdsGiftShowCb {
        override fun onAdShowed(placement: String?, originPl: String?, adId: String?, flag: Int) {
            markFullScreenShown(slot)
        }

        /** Rewarded interstitial only: the SDK's intro screen promises a reward, which here is one hour without ads. */
        override fun onAdRewarded(placement: String?, originPl: String?, adId: String?) {
            if (slot == AdPlacementCatalog.RWI_DEFAULT) grantAdFreeWindow(RWI_AD_FREE_HOURS)
        }

        override fun onAdShowFail(placement: String?, originPl: String?, adId: String?, err: String?) = finish()
        override fun onAdDismissed(placement: String?, originPl: String?, adId: String?) = finish()

        private fun finish() {
            isAoaSuppressed = false
            once()
        }
    }

    // ─── Rewarded do người dùng tự bấm: tắt quảng cáo ────────────────────────

    override fun showRewardedAdFree(onResult: (granted: Boolean) -> Unit) {
        val once = OnceResult(onResult)
        val placement = AdPlacementCatalog.GIFT_ADFREE
        val decision = decide(placement, userInitiated = true)
        if (!decision.allowed) {
            once(false)
            return
        }
        if (!sdk.isLoaded(placement)) {
            sdk.loadRewarded(placement)
            once(false)
            return
        }
        var rewarded = false
        isAoaSuppressed = true
        AppOpenGuard.beforeExternalFlow(clock())
        val started = sdk.showRewarded(placement, object : AdsGiftShowCb {
            override fun onAdRewarded(placement: String?, originPl: String?, adId: String?) {
                rewarded = true
                grantAdFreeWindow(adPolicyGate.rewardedAdFreeHours())
            }

            override fun onAdShowed(placement: String?, originPl: String?, adId: String?, flag: Int) {
                tracker.recordShown(AdPlacementCatalog.GIFT_ADFREE)
            }

            override fun onAdShowFail(placement: String?, originPl: String?, adId: String?, err: String?) {
                isAoaSuppressed = false
                once(false)
            }

            override fun onAdDismissed(placement: String?, originPl: String?, adId: String?) {
                isAoaSuppressed = false
                once(rewarded)
            }
        })
        if (!started) {
            isAoaSuppressed = false
            once(false)
        }
    }

    private fun grantAdFreeWindow(hours: Int) {
        adPolicyGate.grantRewardedAdFreeWindow(hours, clock())
        adFreeStore.save(adPolicyGate.sessionState.value.rewardedAdFreeUntilMs)
    }

    private fun restoreAdFreeWindow() {
        val until = adFreeStore.load()
        if (until > clock()) adPolicyGate.restoreRewardedAdFreeUntil(until)
    }

    // ─── App Open (full_splash, full_resume): app tự gọi, SDK không tự hiện ──

    /** [waitTries] > 0 (cold start only): an ad that is still loading may show within that many short waits, never later. */
    private fun showAppOpen(slot: String, waitTries: Int = 0) {
        if (isAoaSuppressed || sdk.isFullScreenBusy()) return
        if (AppOpenGuard.consume(clock())) return
        val decision = decideOpportunity(slot)
        if (!decision.allowed) return
        if (!sdk.isLoaded(slot)) {
            sdk.loadOpenAd(slot)
            if (waitTries > 0) waitForOpenAd(slot, waitTries)
            return
        }
        presentOpenAd(slot)
    }

    private fun waitForOpenAd(slot: String, triesLeft: Int) {
        if (triesLeft <= 0) return
        postDelayed(SPLASH_WAIT_STEP_MS) {
            // The user may have moved on while the ad was loading: ask everything again before covering the screen.
            val stillFits = startedActivities > 0 && !isAoaSuppressed && !sdk.isFullScreenBusy() && !adPolicyGate.isInSacredZone()
            when {
                !stillFits -> Unit
                !sdk.isLoaded(slot) -> waitForOpenAd(slot, triesLeft - 1)
                else -> presentOpenAd(slot)
            }
        }
    }

    private fun presentOpenAd(slot: String) {
        sdk.showOpenAd(slot, object : AdsShowCb {
            override fun onAdShowed(placement: String?, originPl: String?, adId: String?, flag: Int) {
                markFullScreenShown(slot)
            }
        })
    }

    override fun registerAppOpenAdLifecycle(application: Application) {
        application.registerActivityLifecycleCallbacks(this)
    }

    override fun setAppOpenAdSuppressed(isSuppressed: Boolean) {
        this.isAoaSuppressed = isSuppressed
    }

    // ─── ActivityLifecycleCallbacks: phát hiện "quay lại app" ────────────────

    private var startedActivities = 0
    private var wasInBackground = false

    override fun onActivityStarted(activity: Activity) {
        currentActivity = activity
        val resumedFromBackground = startedActivities == 0 && wasInBackground
        startedActivities++
        if (resumedFromBackground) {
            wasInBackground = false
            // The SDK needs a moment to attach its host activity; the old SDK auto-show waited 1 s as well.
            postDelayed(RESUME_DELAY_MS) { if (startedActivities > 0) showAppOpen(AdPlacementCatalog.FULL_RESUME) }
        }
    }

    override fun onActivityResumed(activity: Activity) {
        currentActivity = activity
    }

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivityStopped(activity: Activity) {
        if (currentActivity === activity) currentActivity = null
        startedActivities = (startedActivities - 1).coerceAtLeast(0)
        // A rotation stops and restarts the activity: that is not leaving the app.
        if (startedActivities == 0 && !activity.isChangingConfigurations) wasInBackground = true
    }

    override fun onActivityDestroyed(activity: Activity) {
        if (currentActivity === activity) currentActivity = null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    /** Calls [block] at most once. */
    private class Once(private val block: () -> Unit) {
        private val done = AtomicBoolean(false)
        operator fun invoke() { if (done.compareAndSet(false, true)) block() }
    }

    private class OnceResult(private val block: (Boolean) -> Unit) {
        private val done = AtomicBoolean(false)
        operator fun invoke(value: Boolean) { if (done.compareAndSet(false, true)) block(value) }
    }

    companion object {
        private const val RESUME_DELAY_MS = 1_000L
        private const val RWI_AD_FREE_HOURS = 1

        /** Cold start waits at most 4 s for the app open ad; after that the user is already using the app. */
        private const val SPLASH_WAIT_STEP_MS = 500L
        private const val SPLASH_WAIT_TRIES = 8

        internal fun isEligible(isVip: Boolean, canRequestAds: Boolean, adUnitId: String = "x"): Boolean =
            !isVip && canRequestAds && adUnitId.isNotBlank()

        internal fun applyTestDeviceIds(testDeviceIds: List<String>) {
            val merged = MobileAds.getRequestConfiguration().toBuilder()
                .setTestDeviceIds(testDeviceIds)
                .build()
            MobileAds.setRequestConfiguration(merged)
        }
    }
}

/** Keeps the rewarded "no ads for 24 hours" window across app restarts. */
interface AdFreeWindowStore {
    fun load(): Long
    fun save(untilMs: Long)

    companion object {
        val None = object : AdFreeWindowStore {
            override fun load(): Long = 0L
            override fun save(untilMs: Long) = Unit
        }
    }
}

class PrefsAdFreeWindowStore(private val prefs: SharedPreferences) : AdFreeWindowStore {
    override fun load(): Long = prefs.getLong(KEY, 0L)
    override fun save(untilMs: Long) {
        prefs.edit().putLong(KEY, untilMs).apply()
    }

    private companion object {
        const val KEY = "ad_free_until_ms"
    }
}
