package com.example.ui.components

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Layout native của SDK cao bằng khung chứa: khung không có chiều cao thì quảng cáo tải xong vẫn vô hình. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NativeAdSlotTest {
  @get:Rule val rule = createComposeRule()

  @Test
  fun loadedAd_getsRealHeightAndALabel_emptySlotTakesNoRoom() {
    var show: (() -> Unit)? = null
    rule.setContent {
      NativeAdSlot(isEnglish = false, showAd = { parent, onShown ->
        show = {
          parent.addView(View(parent.context), ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
          onShown()
        }
      })
    }
    rule.onNodeWithText("Quảng cáo").assertDoesNotExist()
    assertTrue(rule.onNodeWithTag("ad_native").getUnclippedBoundsInRoot().height < 2.dp)

    rule.runOnIdle { show!!() }
    rule.onNodeWithText("Quảng cáo").assertExists()
    rule.onNodeWithTag("ad_native").assertHeightIsAtLeast(NATIVE_AD_HEIGHT)
  }
}
