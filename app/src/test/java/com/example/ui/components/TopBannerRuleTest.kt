package com.example.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Một màn chỉ có một banner; thanh tiêu đề tự chừa chỗ cho thanh trạng thái mỗi khi banner trên cùng vắng mặt. */
class TopBannerRuleTest {
  private fun visible(vip: Boolean = false, top: Boolean = true, bottom: Boolean = true, memoriesTab: Boolean = false, hasMemories: Boolean = true) =
    topBannerVisible(isVip = vip, topAllowed = top, bottomAllowed = bottom, onMemoriesTab = memoriesTab, hasMemories = hasMemories)

  @Test fun normalScreens_showTheTopBanner() = assertTrue(visible())

  @Test fun vipOrRuleRefusal_hidesIt() {
    assertFalse(visible(vip = true))
    assertFalse(visible(top = false))
  }

  @Test fun memoriesScreen_neverShowsTwoBanners() {
    assertFalse(visible(memoriesTab = true))
    assertTrue("banner dưới không được phép thì giữ banner trên", visible(memoriesTab = true, bottom = false))
    assertTrue("chưa có kỷ niệm thì banner dưới không hiện", visible(memoriesTab = true, hasMemories = false))
  }
}
