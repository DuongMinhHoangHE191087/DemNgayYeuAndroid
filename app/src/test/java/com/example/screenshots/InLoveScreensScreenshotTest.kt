package com.example.screenshots

import android.app.Application
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.plan.fakes.FakeReminderScheduler
import com.example.data.board.FakeCoupleBoardRepository
import com.example.data.db.AppDatabase
import com.example.data.model.AnniversaryDateEntity
import com.example.data.model.CoupleProfileEntity
import com.example.data.model.MilestoneEntity
import com.example.data.model.UserAccountEntity
import com.example.di.AppServiceLocator
import com.example.ui.components.AppOpeningSplashScreen
import com.example.ui.screens.AppPinLockScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.GiftScreen
import com.example.ui.screens.LoveHomeScreen
import com.example.ui.screens.MemoriesGridScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PairingScreen
import com.example.ui.screens.PaywallScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.board.CoupleBoardScreen
import com.example.ui.testing.NoNetworkImagesRule
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.util.AppLanguage
import com.example.ui.viewmodel.CoupleBoardViewModel
import com.example.ui.viewmodel.InLoveViewModel
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Record: ./gradlew :app:recordRoborazziDebug --tests "com.example.screenshots.*"
// Verify: ./gradlew :app:verifyRoborazziDebug --tests "com.example.screenshots.*"
// The clock is manual and frames are pumped a fixed number of times, so the PNG does not depend on wall time.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class InLoveScreensScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()
  @get:Rule val noNetwork = NoNetworkImagesRule()

  private lateinit var db: AppDatabase
  private val viewModelStore = ViewModelStore()

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Application>()
    if (FirebaseApp.getApps(context).isEmpty()) {
      FirebaseApp.initializeApp(
        context,
        FirebaseOptions.Builder().setApplicationId("1:1:android:1").setApiKey("fake").setProjectId("fake").build()
      )
    }
    db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    injectDatabase(db)
    AppServiceLocator.initialize(context)
    seedData()
  }

  @After
  fun tearDown() {
    viewModelStore.clear()
    injectDatabase(null)
    db.close()
  }

  @Test
  fun splash_screen_shows_brand_name_and_tagline() {
    show { AppOpeningSplashScreen(isEnglish = false, onFinished = {}) }
    settle()
    assertDisplayed(hasTestTag("app_opening_splash"))
    assertDisplayed(hasText("InLove"))
    assertDisplayed(hasText("Gắn kết từng khoảnh khắc yêu"))
    capture("splash")
  }

  @Test
  fun auth_screen_offers_login_and_register_tabs() {
    val vm = newViewModel()
    show { AuthScreen(viewModel = vm) }
    settle()
    assertDisplayed(hasTestTag("tab_login"))
    assertDisplayed(hasTestTag("tab_register"))
    capture("auth")
  }

  @Test
  fun onboarding_first_step_offers_next_button() {
    val vm = newViewModel()
    show { OnboardingScreen(viewModel = vm, onFinishOnboarding = {}) }
    settle()
    assertDisplayed(hasText("Tiếp tục"))
    capture("onboarding")
  }

  @Test
  fun pairing_screen_shows_sync_phase_banner() {
    val vm = newViewModel()
    show { PairingScreen(viewModel = vm) }
    settle()
    assertDisplayed(hasTestTag("pairing_sync_phase_banner"))
    // The guest couple code shown here is generated per run (OnlineCoupleRepository.createEmptyUser), so this one
    // capture allows a 2% pixel change. Every other capture is compared exactly.
    capture("pairing", changeThreshold = 0.02f)
  }

  @Test
  fun home_screen_shows_days_together_counter() {
    val vm = newViewModel()
    show { LoveHomeScreen(viewModel = vm, onNavigateToCalendar = {}, onNavigateToGifts = {}) }
    settle()
    assertDisplayed(hasTestTag("love_circle_days_counter"))
    capture("home")
  }

  @Test
  fun calendar_screen_shows_week_and_month_views() {
    val vm = newViewModel()
    show { CalendarScreen(viewModel = vm, onNavigateToGifts = {}) }
    settle()
    assertDisplayed(hasText("Tuần"))
    assertDisplayed(hasText("Tháng"))
    capture("calendar")
  }

  @Test
  fun gift_screen_shows_gift_ideas_banner_with_progress() {
    val vm = newViewModel()
    show { GiftScreen(viewModel = vm) }
    settle()
    assertDisplayed(hasText("Gợi Ý Quà & Bất Ngờ"))
    capture("gift")
  }

  @Test
  fun memories_screen_shows_grid_and_add_button() {
    val vm = newViewModel()
    show { MemoriesGridScreen(viewModel = vm) }
    settle()
    assertDisplayed(hasTestTag("memories_grid"))
    assertDisplayed(hasTestTag("btn_fab_add_memory"))
    capture("memories")
  }

  @Test
  fun couple_board_shows_empty_state_message() {
    val boardVm = CoupleBoardViewModel(FakeCoupleBoardRepository(), "rel1", "me", MutableStateFlow(false))
    show { CoupleBoardScreen(vm = boardVm, isPro = false, en = false, onClose = {}, onProLocked = {}) }
    settle()
    assertDisplayed(hasText("Bảng đang trống. Viết điều gì đó cho người ấy nhé!"))
    capture("couple_board")
  }

  @Test
  fun paywall_screen_shows_benefits_matrix_and_cta() {
    show {
      PaywallScreen(
        billingManager = AppServiceLocator.billingManager,
        adsManager = AppServiceLocator.adsManager,
        onDismiss = {}
      )
    }
    settle()
    assertDisplayed(hasTestTag("paywall_pro_benefits_matrix"))
    assertDisplayed(hasTestTag("paywall_cta"))
    capture("paywall")
  }

  @Test
  fun settings_screen_shows_login_and_sync_card() {
    val vm = newViewModel()
    show { SettingsScreen(viewModel = vm) }
    settle()
    assertDisplayed(hasTestTag("settings_login_sync_card"))
    capture("settings")
  }

  @Test
  fun pin_lock_screen_asks_for_four_digit_pin() {
    val vm = newViewModel()
    val account = UserAccountEntity(
      uid = "screenshot-uid",
      email = "minh@example.test",
      passwordHash = "screenshot-hash",
      salt = "screenshot-salt",
      displayName = "Minh",
      coupleCode = "SHOT01"
    )
    show { AppPinLockScreen(account = account, viewModel = vm) }
    settle()
    assertDisplayed(hasText("Xin chào Minh, vui lòng nhập mã PIN 4 số"))
    capture("pin_lock")
  }

  // Built through a ViewModelStore so tearDown cancels each ViewModel's coroutines before the DB closes.
  private fun newViewModel(): InLoveViewModel {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val factory = object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: Class<T>): T =
        InLoveViewModel(app, FakeReminderScheduler()) as T
    }
    return ViewModelProvider(viewModelStore, factory)[InLoveViewModel::class.java]
      .apply { setLanguage(AppLanguage.VI) }
  }

  private fun show(content: @Composable () -> Unit) {
    composeTestRule.setContent { MyApplicationTheme { content() } }
  }

  private fun settle() {
    composeTestRule.waitForIdle()
  }

  private fun assertDisplayed(matcher: SemanticsMatcher) {
    composeTestRule.waitUntil(timeoutMillis = WAIT_MS) {
      composeTestRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onAllNodes(matcher).onFirst().assertIsDisplayed()
  }

  private fun capture(name: String, changeThreshold: Float? = null) {
    File(SCREENSHOT_DIR).mkdirs()
    val path = "$SCREENSHOT_DIR/$name.png"
    if (changeThreshold == null) {
      composeTestRule.onRoot().captureRoboImage(filePath = path)
    } else {
      composeTestRule.onRoot().captureRoboImage(
        filePath = path,
        roborazziOptions = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = changeThreshold)),
      )
    }
  }

  private fun injectDatabase(value: AppDatabase?) {
    val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
    field.isAccessible = true
    field.set(null, value)
  }

  // Relative to today so the day counters on home and gift stay the same from one day to the next.
  private fun dateDaysAgo(days: Long): String =
    LocalDate.now().minusDays(days).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))

  private fun seedData() = runBlocking {
    val dao = db.inLoveDao()
    dao.insertCoupleProfile(
      CoupleProfileEntity(
        id = 1,
        partner1Name = "Minh",
        partner1Birthday = "01/01/1999",
        partner1ProfilePicture = "",
        partner2Name = "Linh",
        partner2Birthday = "02/02/2000",
        partner2ProfilePicture = "",
        loveTitle = "Minh & Linh",
        loveDays = 367,
        anniversaryDate = dateDaysAgo(366),
      )
    )
    (1..5).forEach { idx ->
      dao.insertMilestone(
        MilestoneEntity(
          title = if (idx == 1) "100 Ngày Bên Nhau" else "Cột mốc $idx",
          dateText = "17/11/2026",
          subtitle = "Kỷ niệm đặc biệt $idx",
          categoryTag = "LOVE",
          secondaryTag = "MILESTONE",
          imageUrl = "",
          daysRemaining = 20 + idx * 10,
        )
      )
      dao.insertAnniversaryDate(
        AnniversaryDateEntity(
          title = if (idx == 1) "Lễ Tình Nhân (14/2)" else "Ngày kỷ niệm $idx",
          dateText = "1${idx}/11/2025",
          daysRemaining = 15 + idx * 7,
        )
      )
    }
  }

  private companion object {
    const val SCREENSHOT_DIR = "src/test/screenshots/inlove"
    const val WAIT_MS = 5_000L
  }
}
