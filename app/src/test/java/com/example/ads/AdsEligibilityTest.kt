package com.example.ads

import androidx.test.core.app.ApplicationProvider
import com.example.privacy.AppPrivacyCoordinator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AdsEligibilityTest {

  @Test
  fun vipNeverGetsAds() {
    assertFalse(AdsManagerImpl.isEligible(isVip = true, canRequestAds = true))
  }

  @Test
  fun noConsentNeverGetsAds() {
    assertFalse(AdsManagerImpl.isEligible(isVip = false, canRequestAds = false))
  }

  @Test
  fun blankAdUnitNeverGetsAds() {
    assertFalse(AdsManagerImpl.isEligible(isVip = false, canRequestAds = true, adUnitId = " "))
  }

  @Test
  fun freeUserWithConsentAndUnitGetsAds() {
    assertTrue(AdsManagerImpl.isEligible(isVip = false, canRequestAds = true, adUnitId = "ca-app-pub-x/1"))
  }

  @Test
  fun missingKeysKeepInterstitialAndAppOpenOff() {
    // Công tắc thay hai hằng số tắt cứng: không có khoá từ máy chủ thì chỉ banner bật, dù có ID và đủ điều kiện.
    val manager = AdsManagerImpl(
      adPolicyGate = com.example.monetization.AdPlacementPolicyGate { 0L },
      clock = { 10_000_000L },
      sdk = FakeAdsSdk(),
      units = AdUnitLookup { _, _ -> true },
      consent = kotlinx.coroutines.flow.MutableStateFlow(true),
    )
    assertTrue(manager.decide(com.example.shared.monetization.AdPlacementCatalog.BN_DEFAULT).allowed)
    assertFalse(manager.decide(com.example.shared.monetization.AdPlacementCatalog.FULL_DEFAULT).allowed)
    assertFalse(manager.decide(com.example.shared.monetization.AdPlacementCatalog.FULL_RESUME).allowed)
    assertFalse(manager.decide(com.example.shared.monetization.AdPlacementCatalog.FULL_SPLASH).allowed)
  }

  @Test
  fun unresolvedConsentIsPublishedAsNotAllowedAndPrivacyRowHidden() {
    AppPrivacyCoordinator.attach(ApplicationProvider.getApplicationContext())
    assertFalse("no stored UMP answer in a fresh process must not allow ads", AppPrivacyCoordinator.canRequestAds.value)
    assertEquals(false, AppPrivacyCoordinator.privacyOptionsRequired.value)
  }
}
