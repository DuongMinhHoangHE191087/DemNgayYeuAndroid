package com.example.ui.screens

// The "N days • date" line of the paired-partner card. No start date = 0 days and the date text is only the
// placeholder "Hôm nay" (or a future date), so then only the count stays.
internal fun coupledDaysLine(loveDays: Int, anniversaryDate: String, isEnglish: Boolean): String =
  (if (isEnglish) "$loveDays days" else "$loveDays ngày") + if (loveDays > 0) " • $anniversaryDate 💕" else ""
