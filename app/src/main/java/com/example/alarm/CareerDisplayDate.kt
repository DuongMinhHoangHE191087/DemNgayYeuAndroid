package com.example.alarm

import com.example.data.dossier.CAREER_TYPE
import com.example.data.model.AnniversaryDateEntity
import java.time.LocalDate
import java.util.Locale

// Dòng CAREER giữ năm tạo trong dateText, nên mọi nơi hiển thị phải tự tính năm của lần xuất hiện.
object CareerDisplayDate {

  /** Ngày hiển thị của một dòng: dòng CAREER hiện năm của lần xuất hiện, các loại khác giữ dateText đã lưu. */
  internal fun onOccurrence(anniversary: AnniversaryDateEntity, occurrence: LocalDate): String =
    if (anniversary.type == CAREER_TYPE) {
      String.format(Locale.ROOT, "%02d/%02d/%d", occurrence.dayOfMonth, occurrence.monthValue, occurrence.year)
    } else {
      anniversary.dateText
    }

  /**
   * Như onOccurrence, nhưng tự tính lần xuất hiện kế tiếp từ dateText; dùng ở màn hình không có sẵn ngày đó.
   * Chỉ so theo ngày, không theo giờ báo 09:00: đúng ngày đó thì dù đã quá 09:00 vẫn là hôm nay,
   * vì lịch đếm "còn bao nhiêu ngày" từ chữ này.
   */
  fun upcoming(anniversary: AnniversaryDateEntity): String {
    val parts = anniversary.dateText.split("/")
    val day = parts.getOrNull(0)?.toIntOrNull()
    val month = parts.getOrNull(1)?.toIntOrNull()
    if (anniversary.type != CAREER_TYPE || day == null || month == null) return anniversary.dateText
    val today = AlarmNotificationScheduler.today()
    val occurrence = runCatching {
      val thisYear = AlarmNotificationScheduler.occurrenceDate(day, month, today.year)
      if (thisYear.isBefore(today)) AlarmNotificationScheduler.occurrenceDate(day, month, today.year + 1) else thisYear
    }.getOrNull() ?: return anniversary.dateText
    return onOccurrence(anniversary, occurrence)
  }
}
