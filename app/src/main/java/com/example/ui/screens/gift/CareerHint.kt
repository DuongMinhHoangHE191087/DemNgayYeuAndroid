package com.example.ui.screens.gift

import com.example.shared.calendar.CareerDayCatalog
import java.util.Locale

private val monthsEn = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** Android 13 is the first version with the runtime notification permission (API 33). */
private const val FIRST_RUNTIME_NOTIFICATION_SDK = 33

/**
 * The hint under the occupation chips: which days will remind, or why none will. Null while no occupation is chosen.
 * English names the month, because 02/03 reads as 2 March or 3 February depending on the reader.
 */
internal fun careerHint(occupation: String, region: String, isEnglish: Boolean): String? {
  if (occupation.isBlank()) return null
  val days = CareerDayCatalog.daysFor(occupation, region)
  if (days.isNotEmpty()) {
    val dates = days.joinToString(", ") {
      if (isEnglish) "${it.day} ${monthsEn[it.month - 1]}" else String.format(Locale.ROOT, "%02d/%02d", it.day, it.month)
    }
    return if (isEnglish) "Reminder 1 day before and on $dates" else "Nhắc 1 ngày trước và đúng ngày $dates"
  }
  val hasVietnameseDay = CareerDayCatalog.daysFor(occupation, "VN").isNotEmpty()
  return when {
    hasVietnameseDay && isEnglish -> "No international day for this job yet. Choose Vietnam to get its Vietnamese day."
    hasVietnameseDay -> "Chưa có ngày quốc tế cho nghề này. Chọn Việt Nam để nhận ngày của nghề ở Việt Nam."
    isEnglish -> "This job has no day of its own, so there is no reminder."
    else -> "Nghề này chưa có ngày kỷ niệm riêng nên chưa có nhắc."
  }
}

/**
 * The region the sheet opens on. A never-saved dossier (updatedAtEpochMs == 0) still carries the app-wide "VN" default,
 * which was never the reader's choice, so an English reader starts on International; a saved dossier keeps its own region.
 */
internal fun initialRegion(storedRegion: String, updatedAtEpochMs: Long, isEnglish: Boolean): String {
  val region = storedRegion.ifBlank { "VN" }
  return if (updatedAtEpochMs == 0L && isEnglish && region == "VN") "INTL" else region
}

/** Android 13+ asks for the notification permission only when this save will actually create a reminder. */
internal fun shouldAskNotificationPermission(sdkInt: Int, granted: Boolean, occupation: String, region: String): Boolean =
  sdkInt >= FIRST_RUNTIME_NOTIFICATION_SDK && !granted && CareerDayCatalog.daysFor(occupation, region).isNotEmpty()
