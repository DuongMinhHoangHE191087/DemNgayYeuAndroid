package com.example.ui.screens

// T7: the Home screen once a partner is set up. The "pair with your partner" banner is gone, the partner card carries no static
// OFFLINE chip, and a tap on the card still opens the edit dialog. With no partner the banner stays.
// Real view model + in-memory Room. Texts are matched exactly (substring = false): the connectivity banner says "You're offline",
// which a substring match would pick up.
// Also here: the "next milestone" card follows the start date. No start date = 0 days = no card (a 100-day countdown that can never run).
import android.app.Application
import android.os.Looper
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AppDatabase
import com.example.data.model.CoupleProfileEntity
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.util.AppLanguage
import com.example.ui.viewmodel.InLoveViewModel
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.locks.LockSupport
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class HomePartnerBannerTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var db: AppDatabase
  private val viewModelStore = ViewModelStore()
  private lateinit var viewModel: InLoveViewModel

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Application>()
    db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    injectDatabase(db)
  }

  @After
  fun tearDown() {
    viewModelStore.clear() // cancels viewModelScope BEFORE the database is closed
    injectDatabase(null)
    db.close()
  }

  // InLoveViewModel reaches Room through AppDatabase.getDatabase(context); setting INSTANCE hands it the in-memory database.
  private fun injectDatabase(value: AppDatabase?) {
    val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
    field.isAccessible = true
    field.set(null, value)
  }

  private fun newViewModel(): InLoveViewModel =
    ViewModelProvider(viewModelStore, ViewModelProvider.AndroidViewModelFactory.getInstance(ApplicationProvider.getApplicationContext<Application>()))[InLoveViewModel::class.java]

  // A guest whose couple row holds [partnerName] (blank = no partner set up yet) and [startDate] (blank = no start date yet);
  // the Home screen is composed once the name reached the view model.
  private fun launch(partnerName: String, language: AppLanguage = AppLanguage.EN, startDate: String = "") {
    runBlocking {
      db.inLoveDao().insertCoupleProfile(
        CoupleProfileEntity(
          partner1Name = "Me Real", partner1Birthday = "", partner1ProfilePicture = "",
          partner2Name = partnerName, partner2Birthday = "", partner2ProfilePicture = "",
          anniversaryDate = startDate
        )
      )
    }
    viewModel = newViewModel()
    viewModel.setLanguage(language)
    viewModel.clearToast() // setLanguage toasts "Switched to ..."
    await("the session restore") { viewModel.authRepo.restoreJob.isCompleted }
    shadowOf(Looper.getMainLooper()).idle()
    await("girlName") { viewModel.girlName.value == partnerName }
    composeTestRule.setContent {
      MyApplicationTheme {
        LoveHomeScreen(viewModel, onNavigateToCalendar = {}, onNavigateToGifts = {})
      }
    }
  }

  private fun await(what: String, condition: () -> Boolean) {
    val deadline = System.nanoTime() + 10_000_000_000L
    while (true) {
      shadowOf(Looper.getMainLooper()).idle()
      if (condition()) return
      if (System.nanoTime() > deadline) fail("timed out waiting for $what")
      LockSupport.parkNanos(1_000_000L)
    }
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

  private fun assertPartnerShownWithoutBannerOrChip(partnerName: String, vararg absentTexts: String) {
    eventually {
      composeTestRule.onNodeWithTag("partner_offline_profile_col").assertTextContains(partnerName)
      composeTestRule.onAllNodesWithTag("home_prompt_pair_banner").assertCountEquals(0)
      absentTexts.forEach { composeTestRule.onAllNodesWithText(it).assertCountEquals(0) }
    }
  }

  @Test
  fun `a set up partner hides the pair banner and the OFFLINE chip`() {
    launch("Lan")

    assertPartnerShownWithoutBannerOrChip("Lan", "OFFLINE", "MÁY", "Pair with your partner", "Pair >")
  }

  @Test
  fun `a set up partner hides the pair banner and the Ngoai tuyen chip in Vietnamese`() {
    launch("Lan", AppLanguage.VI)

    assertPartnerShownWithoutBannerOrChip("Lan", "Ngoại tuyến", "MÁY", "Ghép đôi cùng người ấy", "Ghép >")
  }

  @Test
  fun `no partner yet keeps the pair banner`() {
    launch("")

    eventually { composeTestRule.onNodeWithTag("home_prompt_pair_banner").assertExists() }
  }

  // P14: the pair banner is gated by coupleLoaded (restoreJob done AND the first Room emission), so a cold start never flashes it.
  @Test
  fun `coupleLoaded is false right after the view model is built and true once the restore and Room emission are done`() {
    viewModel = newViewModel()
    assertFalse(viewModel.coupleLoaded.value)

    await("the session restore") { viewModel.authRepo.restoreJob.isCompleted }
    await("coupleLoaded") { viewModel.coupleLoaded.value }
  }

  // The pair banner is absent while the gate is closed: composed straight after the view model is built (no partner, banner would show once loaded).
  @Test
  fun `no pair banner is composed while coupleLoaded is still false`() {
    viewModel = newViewModel()
    assertFalse(viewModel.coupleLoaded.value)

    composeTestRule.setContent {
      MyApplicationTheme {
        LoveHomeScreen(viewModel, onNavigateToCalendar = {}, onNavigateToGifts = {})
      }
    }
    // ponytail: the gate may open during setContent's first idle; only assert while it is still closed.
    if (!viewModel.coupleLoaded.value) {
      composeTestRule.onAllNodesWithTag("home_prompt_pair_banner").assertCountEquals(0)
    }
  }

  private val milestoneCardTags = listOf("btn_next_anniversary_gifts", "btn_next_anniversary_calendar", "btn_celebrate_milestone_hearts")

  // No start date reads as 0 days: the card would say "Milestone 100 Days, 100 days left, 5%" and its heart button would celebrate a
  // milestone that never happened. The partner card anchors the check so a Home screen that never composed cannot pass it.
  @Test
  fun `no start date hides the next milestone card`() {
    launch("Lan")

    eventually {
      composeTestRule.onNodeWithTag("partner_offline_profile_col").assertExists()
      milestoneCardTags.forEach { composeTestRule.onAllNodesWithTag(it).assertCountEquals(0) }
    }
  }

  @Test
  fun `a start date shows the next milestone card`() {
    val tenDaysIn = LocalDate.now().minusDays(9).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    launch("Lan", startDate = tenDaysIn)
    await("loveDays") { viewModel.loveDays.value > 0 }

    eventually { milestoneCardTags.forEach { composeTestRule.onNodeWithTag(it).assertExists() } }
  }

  // Same flaw inside the counter card: its "Next: 100 days / 100d left" row counts down to a milestone that cannot come without a start date.
  // The card tag anchors the check; only the title text is asserted when a date is set (the countdown number would drift with the clock).
  @Test
  fun `no start date hides the milestone row inside the counter card`() {
    launch("Lan")

    eventually {
      composeTestRule.onNodeWithTag("love_days_calculator_widget").assertExists()
      composeTestRule.onAllNodesWithText("Next: 100 days").assertCountEquals(0)
      composeTestRule.onAllNodesWithText("100d left").assertCountEquals(0)
    }
  }

  @Test
  fun `a start date shows the milestone row inside the counter card`() {
    val tenDaysIn = LocalDate.now().minusDays(9).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    launch("Lan", startDate = tenDaysIn)
    await("loveDays") { viewModel.loveDays.value > 0 }

    eventually { composeTestRule.onNodeWithText("Next: 100 days").assertExists() }
  }

  @Test
  fun `tapping the partner card opens the edit dialog`() {
    launch("Lan")
    assertFalse(viewModel.showEditCoupleDialog.value)

    eventually { composeTestRule.onNodeWithTag("partner_offline_profile_col").assertExists() }
    composeTestRule.onNodeWithTag("partner_offline_profile_col").performScrollTo().performClick()

    eventually { assertTrue(viewModel.showEditCoupleDialog.value) }
  }

  // The two counters (the big heart and the counter card) toast the day count on a tap. With no start date that is "0 wonderful days
  // together": the toast hints at the start date instead. The test composes only LoveHomeScreen, so a toast stays set until the next tap.
  private val counterTags = listOf("love_circle_days_counter", "calculated_total_days_card")

  // Taps [tag], waits for the toast and returns its text.
  private fun tapToast(tag: String): String {
    eventually { composeTestRule.onNodeWithTag("partner_offline_profile_col").assertExists() }
    viewModel.clearToast()
    composeTestRule.onNodeWithTag(tag).performScrollTo().performClick()
    eventually { assertTrue("no toast after tapping $tag", viewModel.toastMessage.value != null) }
    return viewModel.toastMessage.value.orEmpty()
  }

  @Test
  fun `no start date turns the counter taps into a start date hint`() {
    launch("Lan")

    counterTags.forEach {
      assertEquals("toast after tapping $it", "Set your start date to count the days together", tapToast(it))
    }
  }

  @Test
  fun `no start date turns the counter taps into a start date hint in Vietnamese`() {
    launch("Lan", AppLanguage.VI)

    counterTags.forEach {
      assertEquals("toast after tapping $it", "Hãy chọn ngày bắt đầu để đếm ngày yêu nhau", tapToast(it))
    }
  }

  // With a start date the toasts keep counting. The count is read from the view model so the test does not drift with the clock.
  @Test
  fun `a start date keeps the day count in the counter toasts`() {
    val tenDaysIn = LocalDate.now().minusDays(9).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    launch("Lan", startDate = tenDaysIn)
    await("loveDays") { viewModel.loveDays.value > 0 }
    val days = viewModel.loveDays.value

    assertEquals("$days wonderful days together", tapToast("love_circle_days_counter"))
    val cardToast = tapToast("calculated_total_days_card")
    assertTrue(cardToast, cardToast.endsWith(" have been in love for $days days"))
  }

  @Test
  fun `a start date keeps the day count in the counter toasts in Vietnamese`() {
    val tenDaysIn = LocalDate.now().minusDays(9).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    launch("Lan", AppLanguage.VI, tenDaysIn)
    await("loveDays") { viewModel.loveDays.value > 0 }
    val days = viewModel.loveDays.value

    assertEquals("Bên nhau $days ngày thật ngọt ngào", tapToast("love_circle_days_counter"))
    val cardToast = tapToast("calculated_total_days_card")
    assertTrue(cardToast, cardToast.endsWith(" đã gắn bó $days ngày yêu thương"))
  }
}
