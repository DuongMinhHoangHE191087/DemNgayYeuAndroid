package com.example.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

// The paired-partner card used to print "0 ngày • Hôm nay 💕": with no usable start date the date text is the placeholder
// "Hôm nay" (it is not a date at all), so only the zero count is left. With a start date both parts stay.
class CoupledDaysLineTest {

  @Test
  fun `no start date leaves only the count and drops the placeholder date`() {
    assertEquals("0 days", coupledDaysLine(0, "Hôm nay", isEnglish = true))
    assertEquals("0 ngày", coupledDaysLine(0, "Hôm nay", isEnglish = false))
  }

  @Test
  fun `a start date keeps the count and the date`() {
    assertEquals("10 days • 16/11/2026 💕", coupledDaysLine(10, "16/11/2026", isEnglish = true))
    assertEquals("10 ngày • 16/11/2026 💕", coupledDaysLine(10, "16/11/2026", isEnglish = false))
  }
}
