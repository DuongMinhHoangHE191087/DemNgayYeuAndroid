package com.example.ui.screens

// "Sửa nốt": two cards still printed a fictional day count when there is no usable start date (0 days).
// - HomeCoupleReflectionsCard: the two quotes that carry the count ("... 0 quiet days ...", "0 days together ...") are worded without it.
// - SpecialMilestonesHighlightStrip (Calendar): the 520 / 1,000 / 1,314 day pills count down from a start that does not exist, so they go away.
// With a start date both behave exactly as before. Direct composables: no view model, no database.
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.ui.screens.calendar.SpecialMilestonesHighlightStrip
import com.example.ui.screens.home.HomeCoupleReflectionsCard
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.util.AppLanguage
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class ZeroDaysDisplayTest {

  @get:Rule val composeTestRule = createComposeRule()

  // "0 days" / "0 quiet days" / "0 ngày" as a whole count: a leading digit ("10 days", "100 days") must not match.
  private val zeroDayCount = Regex("(^|\\D)0 (quiet days|days|ngày)")
  private val showsZeroDayCount = SemanticsMatcher("shows a zero day count") { node ->
    node.config.getOrNull(SemanticsProperties.Text)?.any { zeroDayCount.containsMatchIn(it.text) } == true
  }

  // Retries the check until it passes; on a timeout the last run throws the real assertion message.
  private fun eventually(check: () -> Unit) {
    try {
      composeTestRule.waitUntil(timeoutMillis = 5_000) { runCatching { check() }.isSuccess }
    } catch (_: Throwable) {
      // fall through: the final check below reports what is actually wrong
    }
    check()
  }

  // Shows the card, then walks all 12 quotes (the shuffle button wraps around). Every quote must be free of a zero count, and the
  // quotes in [expectAt] (index -> exact text) must be the ones shown at that step.
  private fun walkAllQuotes(days: Int, language: AppLanguage, expectAt: Map<Int, String>) {
    composeTestRule.setContent {
      MyApplicationTheme {
        HomeCoupleReflectionsCard(
          loveDays = days,
          appLanguage = language,
          sectionTag = "tag",
          sectionTitle = "Title",
          shuffleLabel = "Shuffle",
          sendLabel = "Send",
          onShuffle = {},
          onSend = {},
        )
      }
    }
    for (i in 0..11) {
      eventually {
        composeTestRule.onNodeWithText("${i + 1}/12").assertExists()
        composeTestRule.onAllNodes(showsZeroDayCount).assertCountEquals(0)
        expectAt[i]?.let { composeTestRule.onNodeWithText(it).assertExists() }
      }
      if (i < 11) composeTestRule.onNodeWithTag("btn_shuffle_quote").performClick()
    }
  }

  @Test
  fun `no start date words the two count quotes without a day count in English`() {
    walkAllQuotes(
      days = 0,
      language = AppLanguage.EN,
      expectAt = mapOf(
        1 to "Thank you for walking with me through quiet days, shared dinners, and warm evening talks.",
        5 to "Time together is not just a count on a screen, it is every promise we kept along the way.",
      ),
    )
  }

  @Test
  fun `no start date words the two count quotes without a day count in Vietnamese`() {
    walkAllQuotes(
      days = 0,
      language = AppLanguage.VI,
      expectAt = mapOf(
        1 to "Cảm ơn em đã cùng anh đi qua những ngày bình yên, qua những bữa cơm tối và cái ôm cuối ngày.",
        5 to "Thời gian bên nhau không chỉ là một con số, mà là từng bước nhỏ mình cùng giữ lời hứa với nhau.",
      ),
    )
  }

  @Test
  fun `a start date keeps the day count in the two quotes in English`() {
    walkAllQuotes(
      days = 10,
      language = AppLanguage.EN,
      expectAt = mapOf(
        1 to "Thank you for walking with me through 10 quiet days, shared dinners, and warm evening talks.",
        5 to "10 days together is not just a count on a screen, it is every promise we kept along the way.",
      ),
    )
  }

  @Test
  fun `a start date keeps the day count in the two quotes in Vietnamese`() {
    walkAllQuotes(
      days = 10,
      language = AppLanguage.VI,
      expectAt = mapOf(
        1 to "Cảm ơn em đã cùng anh đi qua 10 ngày bình yên, qua những bữa cơm tối và cái ôm cuối ngày.",
        5 to "10 ngày bên nhau không chỉ là một con số, mà là từng bước nhỏ mình cùng giữ lời hứa với nhau.",
      ),
    )
  }

  // The strip has no start-date input of its own: the caller passes the day count, a Qixi date and (when a date exists) a monthiversary.
  private fun showStrip(days: Int, isEnglish: Boolean) {
    composeTestRule.setContent {
      MyApplicationTheme {
        SpecialMilestonesHighlightStrip(
          loveDays = days,
          nextMonthiversary = null,
          nextThatTichIso = "2027-08-10",
          isEnglish = isEnglish,
        )
      }
    }
  }

  private fun assertNoKeyDayPills(vararg counts: String) {
    eventually {
      composeTestRule.onNodeWithTag("calendar_special_milestones_strip").assertExists()
      counts.forEach { composeTestRule.onAllNodes(hasText(it, substring = true)).assertCountEquals(0) }
    }
  }

  @Test
  fun `no start date drops the key day countdown pills in English and keeps the Qixi pill`() {
    showStrip(days = 0, isEnglish = true)

    assertNoKeyDayPills("520", "1,000", "1,314")
    composeTestRule.onNodeWithText("Qixi 7/7 Lunar", substring = true).assertExists()
  }

  @Test
  fun `no start date drops the key day countdown pills in Vietnamese and keeps the Qixi pill`() {
    showStrip(days = 0, isEnglish = false)

    assertNoKeyDayPills("520", "1.000", "1.314")
    composeTestRule.onNodeWithText("Thất Tịch 7/7 ÂL", substring = true).assertExists()
  }

  @Test
  fun `a start date shows the key day countdown pills in English`() {
    showStrip(days = 10, isEnglish = true)

    eventually {
      composeTestRule.onNodeWithText("520 days", substring = true).assertExists()
      composeTestRule.onNodeWithText("510 left", substring = true).assertExists()
    }
  }

  @Test
  fun `a start date shows the key day countdown pills in Vietnamese`() {
    showStrip(days = 10, isEnglish = false)

    eventually {
      composeTestRule.onNodeWithText("520 ngày", substring = true).assertExists()
      composeTestRule.onNodeWithText("còn 510 ngày", substring = true).assertExists()
    }
  }
}
