package com.example.alarm

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.view.View
import android.widget.TextView
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.data.db.AccountDataVault
import com.example.data.db.AppDatabase
import com.example.data.model.CoupleProfileEntity
import com.example.widget.CoupleWidgetProvider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

/**
 * Chưa có ngày bắt đầu thì chưa có cột mốc nào: không báo thức, không bản sao khởi động, không danh sách sắp tới, widget "chưa bắt đầu".
 * Bản cũ hiểu chữ mặc định "Hôm nay" (và mọi chữ rác) là "bây giờ", nên máy chưa có ngày vẫn bị cài 48 báo thức cột mốc.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NoStartDateMilestoneTest {

  private lateinit var context: Context
  private val originalZone: TimeZone = TimeZone.getDefault()
  private val dayMillis = 86_400_000L

  // Mười ngày trước (đồng hồ thật): mọi mốc 30 ngày trở đi còn ở tương lai, nên cài là có báo thức.
  private val start = System.currentTimeMillis() - 10 * dayMillis

  // Cả chữ mặc định của app ("Hôm nay", "Today"), chữ trống, chữ rác, một ngày không có thật,
  // một ngày có đuôi thừa và một ngày năm hai chữ số (năm 24 sau Công nguyên, không phải ngày yêu nhau).
  private val noDateTexts = listOf("", "   ", "Hôm nay", "Today", "abc", "31/04/2026", "12/05/2024abc", "1/1/24")

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    listOf("inlove_account_scope", "love_milestone_boot", "couple_widget").forEach {
      context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit()
    }
    TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
    ShadowAlarmManager.setCanScheduleExactAlarms(true)
  }

  @After
  fun tearDown() {
    TimeZone.setDefault(originalZone)
  }

  private fun textOf(millis: Long, pattern: String = "dd/MM/yyyy"): String =
    SimpleDateFormat(pattern, Locale.ROOT).format(Date(millis))

  private fun schedule(millis: Long, text: String): Int =
    LoveAnniversaryMilestoneScheduler.scheduleMilestonesFromFirestore(context, millis, text, "An")

  // Cùng bộ lọc với LoveMilestoneBootWiringTest: mã 300000..599999 là báo thức cột mốc, trừ 500001 là kiểm tra hằng ngày.
  private fun milestoneCodes(): List<Int> =
    shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms
      .map { shadowOf(it.operation).requestCode }
      .filter { it in 300000..599999 && it != 500001 }
      .sorted()

  private fun dropAlarms() {
    val manager = context.getSystemService(AlarmManager::class.java)
    shadowOf(manager).scheduledAlarms.toList().forEach { it.operation?.let { op -> manager.cancel(op) } }
  }

  // Dọn giữa các vòng lặp để một chữ lỗi không che mất chữ sau.
  private fun reset() {
    dropAlarms()
    LoveAnniversaryMilestoneScheduler.forgetBootCopy(context)
  }

  @Test
  fun noDateArmsNothingAndLeavesNoBootCopy() {
    val leaks = noDateTexts.mapNotNull { text ->
      val armed = schedule(0L, text)
      val codes = milestoneCodes().size
      val copy = LoveAnniversaryMilestoneScheduler.readBootCopy(context)
      reset()
      if (armed != 0 || codes != 0 || copy != null) "'$text': trả về $armed, $codes báo thức, bản sao=${copy != null}" else null
    }
    assertEquals(emptyList<String>(), leaks)
  }

  @Test
  fun noDateSweepsTheAlarmsArmedBefore() {
    val leaks = noDateTexts.mapNotNull { text ->
      val before = schedule(start, textOf(start))
      val armedBefore = milestoneCodes().size
      schedule(0L, text)
      val left = milestoneCodes().size
      reset()
      if (before == 0 || left != 0) "'$text': trước=$before ($armedBefore báo thức), còn lại $left" else null
    }
    assertEquals(emptyList<String>(), leaks)
  }

  @Test
  fun noDateGivesNoUpcomingMilestones() {
    val shown = noDateTexts.filter {
      LoveAnniversaryMilestoneScheduler.getUpcomingMilestones(0L, it).isNotEmpty() ||
        LoveAnniversaryMilestoneScheduler.getUpcomingMilestones(0L, it, isEnglish = true).isNotEmpty()
    }
    assertEquals(emptyList<String>(), shown)
    assertTrue("positive control", LoveAnniversaryMilestoneScheduler.getUpcomingMilestones(0L, textOf(start)).isNotEmpty())
  }

  @Test
  fun hasStartDateIsTrueOnlyForARealDate() {
    val has = { millis: Long, text: String -> LoveAnniversaryMilestoneScheduler.hasStartDate(millis, text) }
    assertTrue("millis alone", has(start, ""))
    assertTrue("a real mark beats the default word", has(start, "Hôm nay"))
    assertTrue("trimmed text", has(0L, "  ${textOf(start)}  "))
    assertTrue("a non-positive mark falls through to the text", has(-1L, textOf(start)))
    assertEquals(emptyList<String>(), noDateTexts.filter { has(0L, it) })
    assertEquals(emptyList<String>(), noDateTexts.filter { has(-1L, it) })
    // Cùng hợp đồng GV-007: chữ không phải ngày vẫn cho "bây giờ" ở bộ đọc ngày; chỉ hasStartDate mới phân biệt được.
    val before = System.currentTimeMillis()
    val parsed = LoveAnniversaryMilestoneScheduler.parseStartDateMillis(0L, "Hôm nay")
    assertTrue(parsed in before..System.currentTimeMillis())
  }

  // GV-007 (golden "trailing-text-ignored") ghim bộ đọc ngày cũ: chữ thừa sau một ngày bị bỏ qua nhưng vẫn ra ngày đó.
  // hasStartDate là câu hỏi chặt hơn: chữ thừa thì chưa phải ngày yêu nhau. Hai bộ đọc không được gộp lại làm một.
  @Test
  fun lenientReaderKeepsTrailingTextWhileHasStartDateStaysStrict() {
    val text = "15/06/2001 abc"
    assertEquals(false, LoveAnniversaryMilestoneScheduler.hasStartDate(0L, text))
    val midnight = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).parse("15/06/2001")!!.time
    assertEquals(midnight, LoveAnniversaryMilestoneScheduler.parseStartDateMillis(0L, text))
  }

  @Test
  fun everyAcceptedDateFormatAndTheMillisAloneStillArm() {
    val unarmed = listOf("dd/MM/yyyy", "dd-MM-yyyy", "yyyy-MM-dd", "d/M/yyyy").filter { pattern ->
      val armed = schedule(0L, textOf(start, pattern))
      reset()
      armed == 0
    }
    assertEquals(emptyList<String>(), unarmed)
    assertTrue("millis without text", schedule(start, "") > 0)
  }

  @Test
  fun aBootCopyWrittenByAnOlderBuildForTheTodayWordArmsNothingAndIsDropped() {
    // Bản cũ đã ghi đúng bản sao này cho máy chưa có ngày; hồ sơ cặp cũng giữ chữ "Hôm nay", nên kiểm tra "có dữ liệu thật đứng sau" vẫn qua.
    context.getSharedPreferences("love_milestone_boot", Context.MODE_PRIVATE).edit()
      .putLong("start_millis", 0L)
      .putString("start_text", "Hôm nay")
      .putString("partner", "An")
      .putString("token", AccountDataVault.currentToken(context))
      .commit()
    val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    try {
      val dao = db.inLoveDao()
      runBlocking {
        dao.insertCoupleProfile(
          CoupleProfileEntity(
            partner1Name = "An", partner1Birthday = "", partner1ProfilePicture = "",
            partner2Name = "Linh", partner2Birthday = "", partner2ProfilePicture = "",
            anniversaryDate = "Hôm nay"
          )
        )
      }

      val armed = runBlocking { LoveAnniversaryMilestoneScheduler.rearmFromBootCopy(context, dao) }

      assertEquals(0, armed)
      assertEquals(emptyList<Int>(), milestoneCodes())
      assertNull(LoveAnniversaryMilestoneScheduler.readBootCopy(context))
    } finally {
      db.close()
    }
  }

  @Test
  fun theWidgetShowsNotStartedInsteadOfDayOne() {
    val widgetId = shadowOf(AppWidgetManager.getInstance(context))
      .createWidget(CoupleWidgetProvider::class.java, R.layout.widget_couple)
    CoupleWidgetProvider.clear(context)
    schedule(start, textOf(start))
    val view = { shadowOf(AppWidgetManager.getInstance(context)).getViewFor(widgetId) }
    assertEquals("positive control", View.VISIBLE, view().findViewById<TextView>(R.id.widget_days).visibility)

    schedule(0L, "Hôm nay")

    assertEquals(View.GONE, view().findViewById<TextView>(R.id.widget_days).visibility)
    assertEquals(
      context.getString(R.string.widget_signed_out),
      view().findViewById<TextView>(R.id.widget_label).text.toString()
    )
  }
}
