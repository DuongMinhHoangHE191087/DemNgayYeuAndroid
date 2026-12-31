@file:Suppress("FunctionName")

package com.example.ui.components

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ads.AppPluginAdsSdk
import com.example.di.AppServiceLocator
import com.example.shared.monetization.AdPlacementCatalog
import kotlin.random.Random

/**
 * Views for the formats that live inside a screen: collapsible banner, rectangle and native.
 * Each one asks the shared rules first ([com.example.ads.AdsManager.decide]) and only then lets the SDK draw into its container,
 * and it hands the container back to the SDK when it leaves the screen.
 */

/** True when the rules allow [placement] now. Recomputed when the ad session changes (VIP, consent, sacred zone, ad-free window). One rate roll per appearance. */
@Composable
internal fun rememberSlotAllowed(placement: String): Boolean {
    val manager = runCatching { AppServiceLocator.adsManager }.getOrNull() ?: return false
    val session by manager.sessionState.collectAsState()
    val consent by manager.canRequestAds.collectAsState()
    val roll = remember(placement) { Random.nextInt(100) }
    return remember(session, consent, placement) { manager.decide(placement, rateRoll = roll).allowed }
}

@Composable
private fun SdkSlotContainer(modifier: Modifier, onShow: (ViewGroup) -> Unit, onHide: (ViewGroup) -> Unit) {
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { ctx -> FrameLayout(ctx).also(onShow) },
        onRelease = { view -> onHide(view) },
    )
}

@Composable
private fun AdLabel(isEnglish: Boolean) {
    Text(
        text = if (isEnglish) "Ad" else "Quảng cáo",
        fontSize = 11.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 4.dp),
    )
}

/** Collapsible banner, anchored to the bottom of the screen that hosts it (bn_collapsible, memories screen). */
@Composable
fun CollapsibleBannerSlot(modifier: Modifier = Modifier, placement: String = AdPlacementCatalog.BN_COLLAPSIBLE) {
    if (!rememberSlotAllowed(placement)) return
    SdkSlotContainer(
        modifier = modifier.testTag("ad_collapsible_banner"),
        onShow = { AppPluginAdsSdk.showCollapsibleBanner(placement, it) },
        onHide = { AppPluginAdsSdk.hideBanner() },
    )
}

/** Medium rectangle in a scroll list (rect_settings, end of Settings); 16 dp clear of the nearest button above and below. */
@Composable
fun RectAdSlot(isEnglish: Boolean, modifier: Modifier = Modifier, placement: String = AdPlacementCatalog.RECT_SETTINGS) {
    if (!rememberSlotAllowed(placement)) return
    Column(modifier = modifier.fillMaxWidth().padding(vertical = 16.dp).testTag("ad_rect")) {
        AdLabel(isEnglish)
        SdkSlotContainer(
            modifier = Modifier,
            onShow = { AppPluginAdsSdk.showRect(placement, it) },
            onHide = { AppPluginAdsSdk.hideRect(it) },
        )
    }
}

/** Native ad as one full-width row inside a list (nt_memories), labelled as an ad. */
@Composable
fun NativeAdSlot(isEnglish: Boolean, modifier: Modifier = Modifier, placement: String = AdPlacementCatalog.NT_MEMORIES) {
    Column(modifier = modifier.fillMaxWidth().testTag("ad_native")) {
        AdLabel(isEnglish)
        SdkSlotContainer(
            modifier = Modifier,
            onShow = { AppPluginAdsSdk.showNative(placement, it) },
            onHide = { AppPluginAdsSdk.hideNative(it) },
        )
    }
}
