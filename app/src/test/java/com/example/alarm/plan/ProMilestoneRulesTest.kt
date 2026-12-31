package com.example.alarm.plan

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProMilestoneRulesTest {
  private val zone = TimeZone.of("Asia/Ho_Chi_Minh")
  private fun at(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0) = toEpochMillis(LocalDateTime(y, m, d, h, min), zone)
  private fun plan(start: LocalDate, now: Long, en: Boolean = false) = ProMilestoneRules.plan(start, "An", en, now, zone)
  private fun List<ProAlert>.code(c: Long) = single { it.code == c }

  @Test
  fun hundredDayMilestone_isAnnounced30And14DaysAhead() {
    // Ngày 100 = 01/01 + 99 ngày = 10/04/2026.
    val p = plan(LocalDate(2026, 1, 1), at(2026, 1, 1, 12))
    assertEquals(at(2026, 3, 11, 9), p.code(600_100).fireAtEpochMillis)
    assertEquals(at(2026, 3, 27, 9), p.code(700_100).fireAtEpochMillis)
    assertTrue(p.code(600_100).body.contains("30 ngày"))
    assertTrue(p.code(700_100).body.contains("14 ngày"))
  }

  @Test
  fun specialDays_getTheFullSetOfAlerts() {
    val p = plan(LocalDate(2026, 1, 1), at(2026, 1, 1, 12))
    for (id in listOf(520L, 1314L)) for (base in listOf(300_000L, 400_000L, 500_000L, 600_000L, 700_000L)) p.code(base + id)
  }

  @Test
  fun monthly_firesOnTheDayAndSkipsFullYearsAndShortMonths() {
    val p = plan(LocalDate(2026, 1, 31), at(2026, 2, 1))
    assertEquals(at(2026, 2, 28, 8, 30), p.code(520_001).fireAtEpochMillis)
    assertEquals(at(2026, 3, 31, 8, 30), p.code(520_002).fireAtEpochMillis)
    assertFalse(p.any { it.code == 520_012L })
  }

  @Test
  fun anniversary_isAnnouncedEarly_andNothingFiresInThePast() {
    val now = at(2026, 5, 20)
    val p = plan(LocalDate(2024, 6, 10), now)
    assertFalse(p.any { it.code == 610_002L }) // 11/05 đã qua
    assertEquals(at(2026, 5, 27, 9), p.code(710_002).fireAtEpochMillis)
    assertTrue(p.all { it.fireAtEpochMillis > now })
  }

  @Test
  fun codesAreUnique_andNeverTouchTheFreeMilestoneOrFixedCodes() {
    val starts = listOf(LocalDate(2026, 1, 31), LocalDate(2020, 2, 29), LocalDate(1990, 7, 1))
    val freeIds = LoveMilestoneRules.DAY_MILESTONES.map { it.days.toLong() } + (1L..100L).map { 10_000L + it }
    val free = freeIds.flatMap { listOf(300_000L + it, 400_000L + it, 500_000L + it) } + listOf(400_001L, 500_001L)
    for (s in starts) {
      val codes = plan(s, at(2026, 6, 1)).map { it.code }
      assertEquals(codes.size, codes.toSet().size)
      assertTrue(codes.intersect(free.toSet()).isEmpty())
    }
  }

  @Test
  fun englishTextIsEnglish() {
    val p = plan(LocalDate(2026, 1, 1), at(2026, 1, 1, 12), en = true)
    assertEquals("🔔 Coming Up: 💎 100 Days in Love", p.code(600_100).title)
    assertTrue(p.code(520_002).title.contains("2 Months Together"))
  }
}
