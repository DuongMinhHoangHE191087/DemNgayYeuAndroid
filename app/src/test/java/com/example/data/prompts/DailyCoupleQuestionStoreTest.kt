package com.example.data.prompts

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DailyCoupleQuestionStoreTest {

  private lateinit var store: DailyCoupleQuestionStore

  @Before
  fun setUp() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val prefs = ctx.getSharedPreferences("test_daily_questions", Context.MODE_PRIVATE)
    prefs.edit().clear().commit()
    store = DailyCoupleQuestionStore(prefs)
  }

  @Test
  fun saveAnswerPersistsResponseStreakAndMemoryFlagPerLocalDate() {
    val day1 = LocalDate.of(2026, 12, 15)
    val day2 = LocalDate.of(2026, 12, 16)

    val initial = store.loadForDate(day2)
    assertEquals("", initial.myAnswer)
    assertEquals(0, initial.streakDays)
    assertFalse(initial.savedToMemory)

    store.saveAnswer(answer = "Going for pho in the rain", partnerNote = "Me too!", date = day1, nowMs = 100L)
    val day2AfterYesterday = store.loadForDate(day2)
    assertEquals(1, day2AfterYesterday.streakDays)
    assertEquals("", day2AfterYesterday.myAnswer)

    val day2Saved = store.saveAnswer(answer = "Holding hands after the movie", date = day2, nowMs = 200L)
    assertEquals(2, day2Saved.streakDays)
    assertEquals(2, day2Saved.answeredCount)
    assertEquals("Holding hands after the movie", day2Saved.myAnswer)

    val marked = store.markSavedToMemory(day2)
    assertTrue(marked.savedToMemory)
    assertEquals("Going for pho in the rain", store.loadForDate(day1).myAnswer)
    assertEquals("Me too!", store.loadForDate(day1).partnerPreviewNote)
  }
}
