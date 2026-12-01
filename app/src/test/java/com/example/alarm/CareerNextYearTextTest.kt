package com.example.alarm

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AccountDataVault
import com.example.data.model.AnniversaryDateEntity
import java.util.Calendar
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CareerNextYearTextTest {

  private lateinit var context: Context
  private val originalZone: TimeZone = TimeZone.getDefault()

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    context.getSharedPreferences("inlove_account_scope", Context.MODE_PRIVATE).edit()
      .putString("scope", AccountDataVault.scopeOf("alice@x.com")).commit()
    TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
    ShadowAlarmManager.setCanScheduleExactAlarms(true)
    val now = Calendar.getInstance().apply { clear(); set(2026, 10, 24, 8, 0, 0) }.timeInMillis
    AlarmNotificationScheduler.nowMillis = { now }
  }

  @After
  fun tearDown() {
    AlarmNotificationScheduler.nowMillis = { System.currentTimeMillis() }
    TimeZone.setDefault(originalZone)
  }

  private fun messages(): List<String> =
    shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms
      .map { shadowOf(it.operation).savedIntent.getStringExtra(ReminderAlarmReceiver.EXTRA_MESSAGE).orEmpty() }

  private fun row(type: String) = AnniversaryDateEntity(
    id = 7, title = "Ngày Thầy thuốc", dateText = "20/11/2026", type = type, isAnnual = true, reminderDaysBefore = 1
  )

  @Test
  fun careerTextShowsOccurrenceYearNotCreationYear() {
    assertTrue(AlarmNotificationScheduler.scheduleAnniversaryNotification(context, row("CAREER"), emptySet()))
    val texts = messages()
    assertEquals(2, texts.size)
    assertTrue(texts.toString(), texts.all { "20/11/2027" in it && "20/11/2026" !in it })
  }

  @Test
  fun otherTypesKeepStoredDateText() {
    AlarmNotificationScheduler.scheduleAnniversaryNotification(context, row("CUSTOM"), emptySet())
    val texts = messages()
    assertEquals(2, texts.size)
    assertTrue(texts.toString(), texts.all { "20/11/2026" in it })
  }

  private fun clockAt(day: Int, hour: Int) {
    val millis = Calendar.getInstance().apply { clear(); set(2026, 10, day, hour, 0, 0) }.timeInMillis
    AlarmNotificationScheduler.nowMillis = { millis }
  }

  // The calendar list sorts and counts days by this text, so on the day itself it must say today, whatever the hour.
  @Test
  fun upcomingOnTheDayItselfShowsTodayEvenAfterNine() {
    clockAt(day = 20, hour = 15)
    assertEquals("20/11/2026", CareerDisplayDate.upcoming(row("CAREER")))
  }

  @Test
  fun upcomingBeforeTheDayShowsThisYear() {
    clockAt(day = 10, hour = 8)
    assertEquals("20/11/2026", CareerDisplayDate.upcoming(row("CAREER")))
  }

  @Test
  fun upcomingAfterTheDayShowsNextYear() {
    clockAt(day = 21, hour = 0)
    assertEquals("20/11/2027", CareerDisplayDate.upcoming(row("CAREER")))
  }

  @Test
  fun upcomingOfAnotherTypeIsTheStoredText() {
    clockAt(day = 20, hour = 15)
    assertEquals("20/11/2026", CareerDisplayDate.upcoming(row("CUSTOM")))
  }
}
