package com.example.ui.screens.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.prompts.DailyCoupleQuestionState
import com.example.shared.prompts.DailyCoupleQuestionCatalog
import com.example.ui.theme.MyApplicationTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class DailyCoupleQuestionCardTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun answerFlow_validatesSavesDisplaysStreakAndBridgesToMemory() {
    val today = LocalDate.of(2026, 12, 16)
    val q = DailyCoupleQuestionCatalog.questionForEpochDay(today.toEpochDay())
    var state by mutableStateOf(
      DailyCoupleQuestionState(
        dateIso = today.toString(),
        question = q,
        myAnswer = "",
        partnerPreviewNote = "",
        savedToMemory = false,
        streakDays = 0,
        answeredCount = 0,
        updatedAtMs = 0L,
      )
    )
    var memoryBridgeCalls = 0

    composeTestRule.setContent {
      MyApplicationTheme {
        DailyCoupleQuestionCard(
          state = state,
          isEnglish = true,
          meLabel = "Minh",
          partnerLabel = "Linh",
          onSaveAnswer = { answer, partnerNote ->
            state = state.copy(
              myAnswer = answer,
              partnerPreviewNote = partnerNote,
              streakDays = 1,
              answeredCount = 1,
            )
          },
          onSaveToMemory = {
            memoryBridgeCalls++
            state = state.copy(savedToMemory = true)
          },
        )
      }
    }

    composeTestRule.onNodeWithTag("daily_question_prompt_text").assertIsDisplayed().assertTextContains(q.promptEn)
    composeTestRule.onNodeWithTag("btn_daily_question_answer").performClick()

    // Empty submission shows validation feedback
    composeTestRule.onNodeWithTag("btn_daily_question_save").performClick()
    composeTestRule.onNodeWithTag("daily_question_error").assertIsDisplayed()

    // Type answer and optional partner note
    composeTestRule.onNodeWithTag("input_daily_question_answer").performTextInput("Warm coffee on a rainy morning")
    composeTestRule.onNodeWithTag("input_daily_partner_note").performTextInput("Best morning ever!")
    composeTestRule.onNodeWithTag("btn_daily_question_save").performClick()

    composeTestRule.onNodeWithTag("daily_question_streak_pill").assertIsDisplayed().assertTextContains("1d streak")
    composeTestRule.onNodeWithTag("daily_question_saved_answer").assertIsDisplayed()
      .assertTextContains("Warm coffee on a rainy morning", substring = true)
    composeTestRule.onNodeWithTag("daily_question_partner_preview", useUnmergedTree = true).assertIsDisplayed()
      .assertTextContains("Linh: Best morning ever!", substring = true)

    composeTestRule.onNodeWithTag("btn_daily_question_save_memory").performClick()
    assertEquals(1, memoryBridgeCalls)
    assertTrue(state.savedToMemory)
    composeTestRule.onNodeWithTag("btn_daily_question_save_memory").assertTextContains("Saved in Memories")
  }
}
