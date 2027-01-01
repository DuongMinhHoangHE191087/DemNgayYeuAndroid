package com.example.alarm

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

/** Báo thức Pro theo đúng trạng thái gói: có Pro thì đặt, mất Pro hoặc huỷ cột mốc thì gỡ hết. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProMilestoneAlarmsTest {
  private lateinit var context: Context
  private val zone: TimeZone = TimeZone.getDefault()

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
    ShadowAlarmManager.setCanScheduleExactAlarms(true)
  }

  @After
  fun tearDown() {
    LoveAnniversaryMilestoneScheduler.isPro = { com.example.billing.EntitlementRepository.cachedIsVip(it) }
    TimeZone.setDefault(zone)
  }

  private fun codes(): Set<Int> = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms
    .map { shadowOf(it.operation).requestCode }.toSet()

  // Ngày bắt đầu là hôm nay nên mọi cột mốc đều ở tương lai.
  private fun schedule() =
    LoveAnniversaryMilestoneScheduler.scheduleMilestonesFromFirestore(context, System.currentTimeMillis(), "", "An")

  private fun isProCode(c: Int) = c >= 600_000 || c in 520_001..521_200 || c in setOf(300_520, 400_520, 500_520, 301_314, 401_314, 501_314)

  @Test
  fun proAlarmsFollowTheEntitlement() {
    LoveAnniversaryMilestoneScheduler.isPro = { false }
    val freeCount = schedule()
    val free = codes()
    assertFalse(free.any(::isProCode))

    LoveAnniversaryMilestoneScheduler.isPro = { true }
    assertTrue(schedule() > freeCount)
    assertTrue(codes().containsAll(free))
    assertTrue(listOf(600_100, 700_100, 500_520, 520_001).all { it in codes() })

    LoveAnniversaryMilestoneScheduler.isPro = { false }
    schedule()
    assertEquals(free, codes())

    LoveAnniversaryMilestoneScheduler.isPro = { true }
    schedule()
    LoveAnniversaryMilestoneScheduler.cancelMilestones(context)
    assertFalse(codes().any(::isProCode))
  }

  @Test
  fun cachedVip_respectsAnAdminRevoke() {
    val prefs = context.getSharedPreferences(com.example.billing.EntitlementRepository.PREFS_NAME, Context.MODE_PRIVATE)
    assertFalse(com.example.billing.EntitlementRepository.cachedIsVip(context))
    prefs.edit().putBoolean("key_last_known_vip", true).commit()
    assertTrue(com.example.billing.EntitlementRepository.cachedIsVip(context))
    prefs.edit().putBoolean("key_server_revoked", true).commit()
    assertFalse(com.example.billing.EntitlementRepository.cachedIsVip(context))
    prefs.edit().clear().commit()
  }
}
