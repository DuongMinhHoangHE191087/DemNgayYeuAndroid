@file:Suppress("FunctionName")

package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.di.AppServiceLocator
import com.example.shared.monetization.AdPlacementCatalog
import com.example.ui.components.RectAdSlot
import com.example.ui.components.pressClickable
import com.example.ui.theme.Primary

/**
 * Pure UI: takes the already-resolved visibility decision and click handler as parameters,
 * rather than reading LocalContext/LocalActivityResultRegistryOwner itself — this is what
 * makes PrivacyOptionsRowTest able to verify the row's actual on-screen visibility without
 * needing to fake an Activity or a wrapped Context.
 */
@Composable
internal fun AdPrivacyOptionsRow(visible: Boolean, isEnglish: Boolean, onClick: () -> Unit) {
  if (!visible) return
  Card(
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF0F5)),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier
      .fillMaxWidth()
      .pressClickable(onClick = onClick)
      .testTag("settings_privacy_options_row")
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(
        imageVector = Icons.Default.Info,
        contentDescription = null,
        tint = Primary
      )
      Spacer(modifier = Modifier.width(12.dp))
      Text(
        if (isEnglish) "Ad Privacy Options" else "Quyền riêng tư quảng cáo",
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium
      )
    }
  }
}

/**
 * End of Settings: the "no ads for 24 hours" button (rewarded, gift_adfree) and the medium rectangle (rect_settings).
 * Each shows only when the shared ad rules allow it; with the default server policy neither does, so nothing changes.
 */
@Composable
internal fun SettingsAdsSection(isEnglish: Boolean, isVip: Boolean, onShowToast: (String) -> Unit) {
  // Always one layout node, even when no ad shows: a lazy-list item that emits nothing keeps the list prefetcher looping.
  Column(modifier = Modifier.fillMaxWidth()) {
    val manager = runCatching { AppServiceLocator.adsManager }.getOrNull()
    if (manager != null) SettingsAdsContent(manager, isEnglish, isVip, onShowToast)
  }
}

@Composable
private fun SettingsAdsContent(manager: com.example.ads.AdsManager, isEnglish: Boolean, isVip: Boolean, onShowToast: (String) -> Unit) {
  val session by manager.sessionState.collectAsState()
  val consent by manager.canRequestAds.collectAsState()
  val canWatch = !isVip && remember(session, consent) {
    manager.decide(AdPlacementCatalog.GIFT_ADFREE, userInitiated = true).allowed
  }
  val adFreeNow = session.rewardedAdFreeUntilMs > System.currentTimeMillis()
  LaunchedEffect(canWatch) { if (canWatch) manager.prepare(AdPlacementCatalog.GIFT_ADFREE) }

  Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
    if (canWatch) {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.9f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().testTag("settings_ad_free_reward")
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          SettingClickableRow(
            icon = Icons.Filled.PlayCircle,
            title = if (isEnglish) "Hide ads for 24 hours" else "Tắt quảng cáo 24 giờ",
            subtitle = when {
              adFreeNow -> if (isEnglish) "Ads are off right now" else "Quảng cáo đang được tắt"
              else -> if (isEnglish) "Watch one short video, then no ads for 24 hours" else "Xem một video ngắn để không còn quảng cáo trong 24 giờ"
            },
            onClick = {
              if (!adFreeNow) manager.showRewardedAdFree { granted ->
                onShowToast(
                  when {
                    granted -> if (isEnglish) "Ads are off for 24 hours" else "Đã tắt quảng cáo trong 24 giờ"
                    else -> if (isEnglish) "The video is not ready yet, try again in a moment" else "Video chưa sẵn sàng, thử lại sau ít giây"
                  }
                )
              }
            }
          )
        }
      }
    }
    RectAdSlot(isEnglish = isEnglish)
  }
}
