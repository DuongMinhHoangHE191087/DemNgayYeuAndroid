package com.example.ads

import android.view.ViewGroup
import com.app.plugin.ads.AdsGiftShowCb
import com.app.plugin.ads.AdsHelper
import com.app.plugin.ads.AdsShowCb

/**
 * The only place the app calls appplugin's `AdsHelper` for ads. [AdsManagerImpl] asks the shared rules first and calls
 * this only when they allow, so a refused slot never reaches the SDK (and tests can prove it with a fake).
 */
interface AdsSdk {
    /** True when the slot's ad is loaded and ready. */
    fun isLoaded(placement: String): Boolean
    fun loadInterstitial(placement: String)
    fun showInterstitial(placement: String, cb: AdsShowCb): Boolean
    /** gift_* (rewarded) and rwi_* (rewarded interstitial) share one SDK entry point; the prefix routes it. */
    fun loadRewarded(placement: String)
    fun showRewarded(placement: String, cb: AdsGiftShowCb): Boolean
    fun loadOpenAd(placement: String)
    fun showOpenAd(placement: String, cb: AdsShowCb): Boolean
    /** True while a full-screen ad is on screen or the user is coming back from tapping an ad. */
    fun isFullScreenBusy(): Boolean

    fun showCollapsibleBanner(placement: String, parent: ViewGroup)
    fun hideBanner()
    fun showRect(placement: String, parent: ViewGroup)
    fun hideRect(parent: ViewGroup)
    /** [onShown] runs when the ad view is really in [parent]. */
    fun showNative(placement: String, parent: ViewGroup, onShown: () -> Unit = {})
    fun hideNative(parent: ViewGroup)
}

/** The real thing: forwards to [AdsHelper]; every call is guarded so an SDK problem degrades to "no ad", never a crash. */
object AppPluginAdsSdk : AdsSdk {
    private fun helper(): AdsHelper = AdsHelper.instance

    /**
     * The SDK chains a second full-screen ad ("Full2") after an interstitial or a rewarded ad by default (flag 3), outside
     * the app's rules. Its config can be reloaded at any time, so the flag is put back to 0 before every load and show.
     */
    private fun ruledHelper(): AdsHelper = helper().also { h -> runCatching { h.currConfig.full2FlagShow = 0 } }

    override fun isLoaded(placement: String): Boolean =
        runCatching { helper().getAdsPlacementConfig(placement, 1)?.isLoaded == true }.getOrDefault(false)

    override fun loadInterstitial(placement: String) {
        runCatching { ruledHelper().loadInterstitialForThisTurn(placement, 0, null, false) }
    }

    override fun showInterstitial(placement: String, cb: AdsShowCb): Boolean =
        runCatching { ruledHelper().showInterstitial(placement, 0, cb) }.getOrDefault(false)

    override fun loadRewarded(placement: String) {
        runCatching { ruledHelper().loadRewardedForThisTurn(placement) }
    }

    override fun showRewarded(placement: String, cb: AdsGiftShowCb): Boolean =
        runCatching { ruledHelper().showRewarded(placement, cb) }.getOrDefault(false)

    override fun loadOpenAd(placement: String) {
        runCatching { helper().loadOpenAdForThisTurn(placement) }
    }

    override fun showOpenAd(placement: String, cb: AdsShowCb): Boolean =
        runCatching {
            // The SDK refuses every app open except full_splash while this flag is false (AppOpenController.showOpenAd).
            // Its own show-on-foreground stays off (InLoveApplication), so only this call can show one.
            ruledHelper().setFlag4ShowResume(true)
            helper().showOpenAd(placement, cb)
        }.getOrDefault(false)

    override fun isFullScreenBusy(): Boolean =
        runCatching { helper().isFullShowing() || helper().isClickAds() }.getOrDefault(false)

    override fun showCollapsibleBanner(placement: String, parent: ViewGroup) {
        runCatching { helper().showBanner(placement, parent, true, null, null) }
    }

    override fun hideBanner() {
        runCatching { helper().hideBanner() }
    }

    override fun showRect(placement: String, parent: ViewGroup) {
        runCatching { helper().showRect(placement, parent) }
    }

    override fun hideRect(parent: ViewGroup) {
        runCatching { helper().hideRect(parent, true) }
    }

    override fun showNative(placement: String, parent: ViewGroup, onShown: () -> Unit) {
        val cb = object : AdsShowCb {
            override fun onAdShowed(placement: String?, originPl: String?, adId: String?, flag: Int) {
                parent.post { onShown() }
            }
        }
        runCatching { helper().showNative(placement, parent, cb, true) }
    }

    override fun hideNative(parent: ViewGroup) {
        runCatching { helper().hideNative(parent, true) }
    }
}
