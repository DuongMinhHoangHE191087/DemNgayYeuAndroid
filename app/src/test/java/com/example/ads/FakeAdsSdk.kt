package com.example.ads

import android.view.ViewGroup
import com.app.plugin.ads.AdsGiftShowCb
import com.app.plugin.ads.AdsShowCb

/** Records every call the app makes to the ad SDK, so tests can prove a refused slot never reaches it. */
class FakeAdsSdk : AdsSdk {
    val calls = mutableListOf<String>()
    val loaded = mutableSetOf<String>()
    var showReturns = true
    var busy = false
    var lastShowCb: AdsShowCb? = null
    var lastGiftCb: AdsGiftShowCb? = null

    private fun record(call: String) { calls += call }

    override fun isLoaded(placement: String) = placement in loaded
    override fun loadInterstitial(placement: String) = record("loadInterstitial:$placement")
    override fun showInterstitial(placement: String, cb: AdsShowCb): Boolean {
        record("showInterstitial:$placement"); lastShowCb = cb; return showReturns
    }
    override fun loadRewarded(placement: String) = record("loadRewarded:$placement")
    override fun showRewarded(placement: String, cb: AdsGiftShowCb): Boolean {
        record("showRewarded:$placement"); lastGiftCb = cb; lastShowCb = cb; return showReturns
    }
    /** When set, an app open ad becomes ready right after it was asked for (a fast network). */
    var openAdLoadsAtOnce = false
    override fun loadOpenAd(placement: String) {
        record("loadOpenAd:$placement")
        if (openAdLoadsAtOnce) loaded += placement
    }
    override fun showOpenAd(placement: String, cb: AdsShowCb): Boolean {
        record("showOpenAd:$placement"); lastShowCb = cb; return showReturns
    }
    override fun isFullScreenBusy() = busy
    override fun showCollapsibleBanner(placement: String, parent: ViewGroup) = record("showCollapsibleBanner:$placement")
    override fun hideBanner() = record("hideBanner")
    override fun showRect(placement: String, parent: ViewGroup) = record("showRect:$placement")
    override fun hideRect(parent: ViewGroup) = record("hideRect")
    override fun showNative(placement: String, parent: ViewGroup, onShown: () -> Unit) = record("showNative:$placement")
    override fun hideNative(parent: ViewGroup) = record("hideNative")

    /** Plays what the SDK does for a shown ad: showed, then dismissed. */
    fun finishShownAd(rewarded: Boolean = false) {
        lastShowCb?.onAdShowed(null, null, null, 1)
        if (rewarded) lastGiftCb?.onAdRewarded(null, null, null)
        lastShowCb?.onAdDismissed(null, null, null)
    }
}
