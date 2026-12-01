package com.example.widget

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.alarm.LoveAnniversaryMilestoneScheduler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CoupleWidgetProviderTest {

  private lateinit var ctx: Context
  private var widgetId = 0
  private val day = 24L * 60 * 60 * 1000

  @Before
  fun setUp() {
    ctx = ApplicationProvider.getApplicationContext()
    CoupleWidgetProvider.clear(ctx)
    widgetId = shadowOf(AppWidgetManager.getInstance(ctx))
      .createWidget(CoupleWidgetProvider::class.java, R.layout.widget_couple)
    CoupleWidgetProvider.clear(ctx)
  }

  @After
  fun tearDown() {
    CoupleWidgetProvider.nowMillis = { System.currentTimeMillis() }
  }

  private fun view(): View = shadowOf(AppWidgetManager.getInstance(ctx)).getViewFor(widgetId)

  private fun days() = view().findViewById<TextView>(R.id.widget_days)

  private fun label() = view().findViewById<TextView>(R.id.widget_label).text.toString()

  private fun assertNotStarted() {
    assertEquals(ctx.getString(R.string.widget_signed_out), label())
    assertEquals(View.GONE, days().visibility)
  }

  private fun assertDay(n: Int) {
    assertEquals(n.toString(), days().text.toString())
    assertEquals(View.VISIBLE, days().visibility)
    assertEquals(ctx.getString(R.string.widget_days_label), label())
  }

  private fun todayText() = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).format(Date())

  @Test
  fun noStartDateShowsNotStarted() {
    assertNotStarted()
  }

  @Test
  fun startTodayShowsDayOne() {
    CoupleWidgetProvider.save(ctx, System.currentTimeMillis())
    assertDay(1)
  }

  @Test
  fun saveThenClearGoesBackToNotStarted() {
    CoupleWidgetProvider.save(ctx, System.currentTimeMillis())
    CoupleWidgetProvider.clear(ctx)
    assertNotStarted()
  }

  @Test
  fun saveFromTextOnlyToday() {
    CoupleWidgetProvider.saveFrom(ctx, 0L, todayText())
    assertDay(1)
  }

  @Test
  fun saveFromEmptyClears() {
    CoupleWidgetProvider.save(ctx, System.currentTimeMillis())
    CoupleWidgetProvider.saveFrom(ctx, 0L, "")
    assertNotStarted()
  }

  // Chữ mặc định của app và chữ rác không phải ngày: bản cũ hiểu là "bây giờ" nên widget hiện ngày 1 khi chưa có ngày bắt đầu.
  @Test
  fun saveFromTodayWordShowsNotStarted() {
    CoupleWidgetProvider.save(ctx, System.currentTimeMillis())
    CoupleWidgetProvider.saveFrom(ctx, 0L, "Hôm nay")
    assertNotStarted()
  }

  @Test
  fun saveFromGarbageTextClears() {
    CoupleWidgetProvider.save(ctx, System.currentTimeMillis())
    CoupleWidgetProvider.saveFrom(ctx, 0L, "abc")
    assertNotStarted()
  }

  @Test
  fun saveFromMillisTodayWithEmptyText() {
    CoupleWidgetProvider.saveFrom(ctx, System.currentTimeMillis(), "")
    assertDay(1)
  }

  @Test
  fun midnightAlarmIsSetWithinOneDay() {
    CoupleWidgetProvider.save(ctx, System.currentTimeMillis())
    val alarm = shadowOf(ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager).peekNextScheduledAlarm()
    assertNotNull(alarm)
    assertEquals(AlarmManager.RTC, alarm!!.type)
    val now = System.currentTimeMillis()
    assertTrue(alarm.triggerAtMs > now && alarm.triggerAtMs <= now + day)
  }

  @Test
  fun realAlarmRedrawsNextDayAndSchedulesAgain() {
    val manager = shadowOf(ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
    CoupleWidgetProvider.save(ctx, System.currentTimeMillis())
    // Start at this morning's midnight (a date picker gives midnight), so the next midnight is exactly one day on.
    CoupleWidgetProvider.save(ctx, manager.nextScheduledAlarm!!.triggerAtMs - day)
    assertDay(1)
    val first = manager.nextScheduledAlarm!!
    CoupleWidgetProvider.nowMillis = { first.triggerAtMs + 1000 }
    // Robolectric only routes broadcasts that match a manifest filter; deliver the alarm's real intent by hand.
    val intent = shadowOf(first.operation!!).savedIntent
    assertEquals(CoupleWidgetProvider::class.java.name, intent.component?.className)
    CoupleWidgetProvider().onReceive(ctx, intent)
    assertDay(2)
    val next = manager.peekNextScheduledAlarm()
    assertNotNull(next)
    assertTrue(next!!.triggerAtMs > first.triggerAtMs)
  }

  @Test
  fun disablingTheLastWidgetCancelsTheAlarm() {
    CoupleWidgetProvider.save(ctx, System.currentTimeMillis())
    CoupleWidgetProvider().onDisabled(ctx)
    assertNull(shadowOf(ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager).peekNextScheduledAlarm())
  }

  @Test
  fun cancelMilestonesClearsWidgetButForgettingBootCopyDoesNot() {
    CoupleWidgetProvider.save(ctx, System.currentTimeMillis())
    LoveAnniversaryMilestoneScheduler.forgetBootCopy(ctx)
    assertDay(1)
    LoveAnniversaryMilestoneScheduler.cancelMilestones(ctx)
    assertNotStarted()
  }
}
