package com.example.data.prompts

import android.content.SharedPreferences
import com.example.shared.prompts.DailyCoupleQuestion
import com.example.shared.prompts.DailyCoupleQuestionCatalog
import java.time.LocalDate
import org.json.JSONObject

/** Snapshot of today's daily couple prompt, saved response, streak, and memory-bridge state. */
data class DailyCoupleQuestionState(
  val dateIso: String,
  val question: DailyCoupleQuestion,
  val myAnswer: String,
  val partnerPreviewNote: String,
  val savedToMemory: Boolean,
  val streakDays: Int,
  val answeredCount: Int,
  val updatedAtMs: Long,
)

/**
 * Local-first persistence for daily couple prompt answers using `SharedPreferences`.
 * Stores lightweight per-date JSON entries without touching the Room schema.
 */
class DailyCoupleQuestionStore(
  private val prefs: SharedPreferences,
) {
  fun loadForDate(date: LocalDate = LocalDate.now()): DailyCoupleQuestionState {
    val question = DailyCoupleQuestionCatalog.questionForEpochDay(date.toEpochDay())
    val root = readRoot()
    val dateIso = date.toString()
    val entry = root.optJSONObject(dateIso)
    val answeredDays = extractAnsweredEpochDays(root)
    return DailyCoupleQuestionState(
      dateIso = dateIso,
      question = question,
      myAnswer = entry?.optString(KEY_MY_ANSWER).orEmpty(),
      partnerPreviewNote = entry?.optString(KEY_PARTNER_NOTE).orEmpty(),
      savedToMemory = entry?.optBoolean(KEY_SAVED_MEMORY, false) ?: false,
      streakDays = DailyCoupleQuestionCatalog.calculateAnswerStreak(answeredDays, date.toEpochDay()),
      answeredCount = answeredDays.size,
      updatedAtMs = entry?.optLong(KEY_UPDATED_AT, 0L) ?: 0L,
    )
  }

  fun saveAnswer(
    answer: String,
    partnerNote: String = "",
    date: LocalDate = LocalDate.now(),
    nowMs: Long = System.currentTimeMillis(),
  ): DailyCoupleQuestionState {
    val cleanedAnswer = answer.trim()
    val cleanedPartnerNote = partnerNote.trim()
    val dateIso = date.toString()
    val root = readRoot()
    if (cleanedAnswer.isEmpty() && cleanedPartnerNote.isEmpty()) {
      root.remove(dateIso)
    } else {
      val existing = root.optJSONObject(dateIso) ?: JSONObject()
      val question = DailyCoupleQuestionCatalog.questionForEpochDay(date.toEpochDay())
      existing.put(KEY_QUESTION_ID, question.id)
      existing.put(KEY_MY_ANSWER, cleanedAnswer)
      if (cleanedPartnerNote.isNotEmpty() || existing.has(KEY_PARTNER_NOTE)) {
        existing.put(KEY_PARTNER_NOTE, cleanedPartnerNote)
      }
      existing.put(KEY_UPDATED_AT, nowMs)
      root.put(dateIso, existing)
    }
    trimOldestIfNeeded(root)
    prefs.edit().putString(PREF_ENTRIES_JSON, root.toString()).apply()
    return loadForDate(date)
  }

  fun markSavedToMemory(date: LocalDate = LocalDate.now()): DailyCoupleQuestionState {
    val dateIso = date.toString()
    val root = readRoot()
    val entry = root.optJSONObject(dateIso) ?: return loadForDate(date)
    entry.put(KEY_SAVED_MEMORY, true)
    root.put(dateIso, entry)
    prefs.edit().putString(PREF_ENTRIES_JSON, root.toString()).apply()
    return loadForDate(date)
  }

  private fun readRoot(): JSONObject {
    val raw = prefs.getString(PREF_ENTRIES_JSON, null) ?: return JSONObject()
    return runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
  }

  private fun extractAnsweredEpochDays(root: JSONObject): Set<Long> = buildSet {
    val keys = root.keys()
    while (keys.hasNext()) {
      val key = keys.next()
      val entry = root.optJSONObject(key) ?: continue
      if (entry.optString(KEY_MY_ANSWER).isBlank()) continue
      runCatching { LocalDate.parse(key).toEpochDay() }.getOrNull()?.let(::add)
    }
  }

  private fun trimOldestIfNeeded(root: JSONObject) {
    val keys = buildList {
      val it = root.keys()
      while (it.hasNext()) add(it.next())
    }.sorted()
    val overflow = keys.size - MAX_RETAINED_DAYS
    if (overflow > 0) {
      keys.take(overflow).forEach { root.remove(it) }
    }
  }

  companion object {
    const val PREF_FILE_NAME = "inlove_daily_couple_questions"
    private const val PREF_ENTRIES_JSON = "daily_entries_v1"
    private const val KEY_QUESTION_ID = "questionId"
    private const val KEY_MY_ANSWER = "myAnswer"
    private const val KEY_PARTNER_NOTE = "partnerNote"
    private const val KEY_SAVED_MEMORY = "savedToMemory"
    private const val KEY_UPDATED_AT = "updatedAtMs"
    private const val MAX_RETAINED_DAYS = 180
  }
}
