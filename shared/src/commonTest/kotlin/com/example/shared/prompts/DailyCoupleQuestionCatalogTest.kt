package com.example.shared.prompts

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DailyCoupleQuestionCatalogTest {

  @Test
  fun catalogContainsAtLeastSixtyCuratedBilingualPromptsWithUniqueIds() {
    val questions = DailyCoupleQuestionCatalog.QUESTIONS
    assertTrue(questions.size >= 60, "Expected at least 60 curated prompts, got ${questions.size}")
    assertEquals(questions.size, questions.map { it.id }.toSet().size)
    assertTrue(questions.all { it.promptVi.isNotBlank() && it.promptEn.isNotBlank() })
    assertEquals(DailyQuestionCategory.entries.toSet(), questions.map { it.category }.toSet())
  }

  @Test
  fun questionForEpochDayIsDeterministicAndHandlesNegativeInputs() {
    val dayA = DailyCoupleQuestionCatalog.questionForEpochDay(20_000L)
    val dayARepeat = DailyCoupleQuestionCatalog.questionForEpochDay(20_000L)
    val dayB = DailyCoupleQuestionCatalog.questionForEpochDay(20_001L)
    val negative = DailyCoupleQuestionCatalog.questionForEpochDay(-5L)

    assertEquals(dayA, dayARepeat)
    assertNotEquals(dayA.id, dayB.id)
    assertTrue(negative.promptVi.isNotBlank())
  }

  @Test
  fun calculateAnswerStreakHandlesTodayYesterdayAndGaps() {
    assertEquals(0, DailyCoupleQuestionCatalog.calculateAnswerStreak(emptySet(), 100L))
    assertEquals(3, DailyCoupleQuestionCatalog.calculateAnswerStreak(setOf(98L, 99L, 100L), 100L))
    // Active streak stays intact before user answers today.
    assertEquals(2, DailyCoupleQuestionCatalog.calculateAnswerStreak(setOf(98L, 99L), 100L))
    // Gap breaks streak cleanly.
    assertEquals(1, DailyCoupleQuestionCatalog.calculateAnswerStreak(setOf(97L, 100L), 100L))
    assertEquals(0, DailyCoupleQuestionCatalog.calculateAnswerStreak(setOf(97L, 98L), 100L))
  }

  @Test
  fun nextLandmarkMilestoneSurfacesSpecialAnniversariesWithoutBreakingEarly100() {
    assertEquals(100, DailyCoupleQuestionCatalog.nextLandmarkMilestone(0))
    assertEquals(100, DailyCoupleQuestionCatalog.nextLandmarkMilestone(10))
    assertEquals(200, DailyCoupleQuestionCatalog.nextLandmarkMilestone(100))
    assertEquals(365, DailyCoupleQuestionCatalog.nextLandmarkMilestone(300))
    assertEquals(500, DailyCoupleQuestionCatalog.nextLandmarkMilestone(365))
    assertEquals(730, DailyCoupleQuestionCatalog.nextLandmarkMilestone(600))
    assertEquals(1000, DailyCoupleQuestionCatalog.nextLandmarkMilestone(730))
    assertEquals(4000, DailyCoupleQuestionCatalog.nextLandmarkMilestone(3650))

    assertEquals("1 Year", DailyCoupleQuestionCatalog.landmarkBadgeText(365, isEnglish = true))
    assertEquals("Cột mốc 1.000 ngày", DailyCoupleQuestionCatalog.landmarkBadgeText(1000, isEnglish = false))
    assertNull(DailyCoupleQuestionCatalog.landmarkBadgeText(200, isEnglish = true))
  }

  @Test
  fun milestoneProgressFractionStaysBoundedBetweenMinAndOne() {
    val early = DailyCoupleQuestionCatalog.milestoneProgressFraction(1)
    val midYear = DailyCoupleQuestionCatalog.milestoneProgressFraction(332)
    assertTrue(early in 0.05f..1f)
    assertTrue(midYear in 0.4f..0.6f)
  }
}
