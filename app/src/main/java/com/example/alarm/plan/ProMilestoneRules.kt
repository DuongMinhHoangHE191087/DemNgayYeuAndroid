package com.example.alarm.plan

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus

/** Một báo thức thêm của gói Pro; [code] là mã request Android, không đụng dải mã nào khác (xem AndroidReminderKeysTest). */
data class ProAlert(val code: Long, val fireAtEpochMillis: Long, val title: String, val body: String, val route: String)

/**
 * Nhắc hẹn chỉ có ở gói Pro, đúng như màn Premium hứa: báo sớm 30 và 14 ngày trước mỗi cột mốc, hai mốc 520 và 1.314 ngày,
 * và báo đúng ngày tròn tháng. Thuần Kotlin; lớp Android chỉ đặt báo thức theo danh sách trả về.
 */
object ProMilestoneRules {
  private val NINE_AM = LocalTime(9, 0)
  private val EIGHT_THIRTY = LocalTime(8, 30)
  private const val MONTH_ID_BASE = 20_000L
  private const val MONTHS_AHEAD = 12
  private const val YEARS_AHEAD = 4
  private const val MAX_YEARS = 100
  private val SPECIAL_DAYS = listOf(
    LoveMilestoneRules.DayMilestone(520, "💗 520 Ngày Yêu", "💗 520 Days of Love"),
    LoveMilestoneRules.DayMilestone(1314, "💞 1.314 Ngày Trọn Đời", "💞 1,314 Days, a Lifetime")
  )

  // 3 ngày, 1 ngày và đúng ngày dùng lại dải mã của cột mốc thường; 30 và 14 ngày có dải riêng.
  private const val EARLY_30 = 600_000L
  private const val EARLY_14 = 700_000L
  private const val THREE_DAYS = 300_000L
  private const val ONE_DAY = 400_000L
  private const val DAY_OF = 500_000L

  fun plan(start: LocalDate, partnerName: String, isEnglish: Boolean, nowMillis: Long, zone: TimeZone): List<ProAlert> {
    val today = toLocalDateTime(nowMillis, zone).date
    val out = mutableListOf<ProAlert>()

    fun add(code: Long, day: LocalDate, time: LocalTime, kind: ReminderKind, args: ReminderTextArgs, route: String) {
      val epoch = toEpochMillis(LocalDateTime(day, time), zone)
      if (epoch <= nowMillis) return
      val text = ReminderTexts.of(kind, isEnglish, args)
      out += ProAlert(code, epoch, text.title, text.body, route)
    }

    fun early(id: Long, date: LocalDate, args: ReminderTextArgs) {
      add(EARLY_30 + id, date.minus(30, DateTimeUnit.DAY), NINE_AM, ReminderKind.ADVANCE, args.copy(daysBefore = 30), "calendar")
      add(EARLY_14 + id, date.minus(14, DateTimeUnit.DAY), NINE_AM, ReminderKind.ADVANCE, args.copy(daysBefore = 14), "calendar")
    }

    fun args(name: String, date: LocalDate) = ReminderTextArgs(title = name, dateText = dateText(date), partnerName = partnerName)

    for (m in LoveMilestoneRules.DAY_MILESTONES + SPECIAL_DAYS) {
      val date = start.plus(m.days - 1, DateTimeUnit.DAY)
      val a = args(if (isEnglish) m.en else m.vi, date)
      early(m.days.toLong(), date, a)
      if (m in SPECIAL_DAYS) {
        val id = m.days.toLong()
        add(THREE_DAYS + id, date.minus(3, DateTimeUnit.DAY), NINE_AM, ReminderKind.LOVE_MILESTONE_THREE_DAYS, a, "calendar")
        add(ONE_DAY + id, date.minus(1, DateTimeUnit.DAY), NINE_AM, ReminderKind.LOVE_MILESTONE_ONE_DAY, a, "calendar")
        add(DAY_OF + id, date, EIGHT_THIRTY, ReminderKind.LOVE_MILESTONE_DAY_OF, a, "home")
      }
    }

    for (year in today.year..today.year + YEARS_AHEAD) {
      val years = year - start.year
      if (years !in 1..MAX_YEARS) continue
      val date = occurrenceDate(start.day, start.month.number, year)
      early(10_000L + years, date, args(LoveMilestoneRules.annualName(years, isEnglish), date))
    }

    // Tròn năm đã có cột mốc hằng năm nên bỏ các bội số của 12.
    val monthsNow = (today.year - start.year) * 12 + (today.month.number - start.month.number)
    for (months in maxOf(1, monthsNow)..monthsNow + MONTHS_AHEAD) {
      if (months % 12 == 0 || months > MAX_YEARS * 12) continue
      val date = start.plus(months, DateTimeUnit.MONTH)
      val name = if (isEnglish) "💕 $months ${if (months == 1) "Month" else "Months"} Together" else "💕 Tròn $months Tháng Yêu Nhau"
      add(DAY_OF + MONTH_ID_BASE + months, date, EIGHT_THIRTY, ReminderKind.LOVE_MILESTONE_DAY_OF, args(name, date), "home")
    }
    return out
  }

  private fun dateText(date: LocalDate): String =
    "${date.day.toString().padStart(2, '0')}/${date.month.number.toString().padStart(2, '0')}/${date.year.toString().padStart(4, '0')}"
}
