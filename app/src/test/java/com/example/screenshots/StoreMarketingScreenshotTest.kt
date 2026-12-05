package com.example.screenshots

import android.app.Application
import android.content.Context
import android.graphics.drawable.ColorDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import coil.Coil
import coil.ImageLoader
import coil.decode.DataSource
import coil.intercept.Interceptor
import coil.request.ImageResult
import coil.request.SuccessResult
import com.example.alarm.plan.fakes.FakeReminderScheduler
import com.example.data.board.FakeCoupleBoardRepository
import com.example.data.db.AppDatabase
import com.example.data.model.AnniversaryDateEntity
import com.example.data.model.ChecklistItemEntity
import com.example.data.model.CoupleProfileEntity
import com.example.data.model.MilestoneEntity
import com.example.data.model.OnlineStatus
import com.example.data.model.OnlineUserEntity
import com.example.data.model.SharedMemoryEntity
import com.example.data.sync.NetworkMonitor
import com.example.di.AppServiceLocator
import com.example.shared.board.BoardDoc
import com.example.shared.board.BoardElement
import com.example.shared.board.BoardElementType
import com.example.shared.board.BoardReaction
import com.example.shared.board.QPoint
import com.example.shared.board.StrokeCodec
import com.example.shared.dossier.LoveLanguage
import com.example.shared.dossier.PartnerDossier
import com.example.shared.dossier.PartnerFoodAndCare
import com.example.shared.dossier.PartnerSizes
import com.example.shared.dossier.SecretHintNote
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.GiftScreen
import com.example.ui.screens.LoveHomeScreen
import com.example.ui.screens.MemoriesGridScreen
import com.example.ui.screens.PairingScreen
import com.example.ui.screens.board.CoupleBoardScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.util.AppLanguage
import com.example.ui.viewmodel.CoupleBoardViewModel
import com.example.ui.viewmodel.InLoveViewModel
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Record clean bilingual store UI screenshots:
// ./gradlew :app:recordRoborazziDebug --tests "com.example.screenshots.StoreMarketingScreenshotTest"
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class StoreMarketingScreenshotTest {

  private class LocalFixturesCoilRule : TestWatcher() {
    override fun starting(description: Description) {
      val context = ApplicationProvider.getApplicationContext<Context>()
      Coil.setImageLoader(
        ImageLoader.Builder(context)
          .components {
            add(object : Interceptor {
              override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
                val data = chain.request.data.toString()
                return if (data.startsWith("http://") || data.startsWith("https://")) {
                  SuccessResult(ColorDrawable(0xFFFCE4EC.toInt()), chain.request, DataSource.MEMORY)
                } else {
                  chain.proceed(chain.request)
                }
              }
            })
          }
          .build()
      )
    }

    override fun finished(description: Description) {
      Coil.reset()
    }
  }

  @get:Rule val composeTestRule = createComposeRule()
  @get:Rule val localCoilRule: TestWatcher = LocalFixturesCoilRule()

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
    forceOnlineForScreenshots()
  }

  @After
  fun tearDown() {
    viewModelStore.clear()
    injectDatabase(null)
    db.close()
  }

  @Test
  fun capture_store_vi() {
    runBlocking { seedStoreData(isEnglish = false) }
    captureLocaleSuite(isEnglish = false, suffix = "vi")
  }

  @Test
  fun capture_store_en() {
    runBlocking { seedStoreData(isEnglish = true) }
    captureLocaleSuite(isEnglish = true, suffix = "en")
  }

  private fun captureLocaleSuite(isEnglish: Boolean, suffix: String) {
    val lang = if (isEnglish) AppLanguage.EN else AppLanguage.VI
    val vm = newViewModel(lang)
    val boardRepo = FakeCoupleBoardRepository().apply {
      board.value = buildSampleBoardDoc(isEnglish)
    }
    val boardVm = CoupleBoardViewModel(boardRepo, "rel_store", "me", MutableStateFlow(false))
    var activeScreen by mutableStateOf("home")

    show {
      when (activeScreen) {
        "home" -> LoveHomeScreen(viewModel = vm, onNavigateToCalendar = {}, onNavigateToGifts = {})
        "calendar" -> CalendarScreen(viewModel = vm, onNavigateToGifts = {})
        "gift" -> GiftScreen(viewModel = vm)
        "memories" -> MemoriesGridScreen(viewModel = vm)
        "couple_board" -> CoupleBoardScreen(vm = boardVm, isPro = false, en = isEnglish, onClose = {}, onProLocked = {})
        "pairing" -> PairingScreen(viewModel = vm)
      }
    }

    // 1. Home
    activeScreen = "home"
    settle()
    assertDisplayed(hasTestTag("love_circle_days_counter"))
    capture("home_$suffix")

    // 2. Calendar
    activeScreen = "calendar"
    settle()
    assertDisplayed(hasText(if (isEnglish) "Week" else "Tuần"))
    assertDisplayed(hasText(if (isEnglish) "3 special dates" else "3 ngày đặc biệt"))
    capture("calendar_$suffix")

    // 3. Gift & Partner Dossier
    activeScreen = "gift"
    settle()
    assertDisplayed(hasText(if (isEnglish) "Gift & Surprise Ideas" else "Gợi Ý Quà & Bất Ngờ"))
    capture("gift_$suffix")

    // 4. Memories Grid
    activeScreen = "memories"
    settle()
    assertDisplayed(hasTestTag("memories_grid"))
    capture("memories_$suffix")

    // 5. Couple Board (populated with chalk heart + romantic note)
    activeScreen = "couple_board"
    settle()
    assertDisplayed(hasText(if (isEnglish) "Couple Board" else "Bảng Đen Đôi"))
    capture("couple_board_$suffix")

    // 6. Pairing
    activeScreen = "pairing"
    settle()
    assertDisplayed(hasTestTag("pairing_sync_phase_banner"))
    capture("pairing_$suffix")
  }

  private fun buildSampleBoardDoc(isEnglish: Boolean): BoardDoc {
    val now = System.currentTimeMillis()
    val heartPoints = (0..72).map { i ->
      val t = i * (2.0 * Math.PI / 72.0)
      val hx = 16.0 * sin(t) * sin(t) * sin(t)
      val hy = -(13.0 * cos(t) - 5.0 * cos(2 * t) - 2.0 * cos(3 * t) - cos(4 * t))
      QPoint((512 + hx * 13.5).toInt().coerceIn(0, 1023), (380 + hy * 13.5).toInt().coerceIn(0, 1023))
    }
    val elements = mapOf(
      "strokeHeart" to BoardElement(
        t = BoardElementType.STROKE,
        by = "partner",
        at = now - 60_000L,
        z = 1,
        c = "#FF5C8A",
        w = 4,
        b = "pen",
        p = StrokeCodec.encode(heartPoints),
      ),
      "noteText" to BoardElement(
        t = BoardElementType.TEXT,
        by = "partner",
        at = now - 30_000L,
        z = 2,
        s = if (isEnglish) "Goodnight my love!" else "Chúc em ngủ ngon!",
        x = 512,
        y = 740,
        size = 4,
        c = "#FFFFFF",
        f = "hand",
      ),
      "sparkIcon" to BoardElement(
        t = BoardElementType.ICON,
        by = "me",
        at = now - 15_000L,
        z = 3,
        k = "❤️",
        x = 780,
        y = 260,
        size = 3,
      ),
    )
    return BoardDoc(
      rev = 3,
      updatedBy = "partner",
      updatedAtMs = now,
      frameId = "chalk_classic",
      background = "black",
      elements = elements,
      reactions = mapOf("partner" to BoardReaction("😍", now - 10_000L)),
    )
  }

  private fun newViewModel(lang: AppLanguage): InLoveViewModel {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val factory = object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: Class<T>): T =
        InLoveViewModel(app, FakeReminderScheduler()) as T
    }
    return ViewModelProvider(viewModelStore, factory)[InLoveViewModel::class.java]
      .apply { setLanguage(lang) }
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

  private fun capture(name: String) {
    File(SCREENSHOT_DIR).mkdirs()
    val path = "$SCREENSHOT_DIR/$name.png"
    composeTestRule.onRoot().captureRoboImage(filePath = path)
  }

  private fun forceOnlineForScreenshots() {
    runCatching {
      val field = NetworkMonitor::class.java.getDeclaredField("_isOnline")
      field.isAccessible = true
      @Suppress("UNCHECKED_CAST")
      val flow = field.get(AppServiceLocator.networkMonitor) as MutableStateFlow<Boolean>
      flow.value = true
    }
  }

  private fun injectDatabase(value: AppDatabase?) {
    val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
    field.isAccessible = true
    field.set(null, value)
  }

  private fun fixtureUri(filename: String): String {
    val file = File(FIXTURE_DIR, filename).canonicalFile
    return file.toURI().toString()
  }

  private fun dateDaysAgo(days: Long): String =
    LocalDate.now().minusDays(days).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))

  private fun dateDaysAhead(days: Long): String =
    LocalDate.now().plusDays(days).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))

  private suspend fun seedStoreData(isEnglish: Boolean) {
    val dao = db.inLoveDao()
    dao.insertCoupleProfile(
      CoupleProfileEntity(
        id = 1,
        partner1Name = "Minh",
        partner1Birthday = "15/05/1999",
        partner1ProfilePicture = fixtureUri("avatar_minh.png"),
        partner2Name = "Linh",
        partner2Birthday = "20/08/2000",
        partner2ProfilePicture = fixtureUri("avatar_linh.png"),
        loveTitle = "Minh & Linh",
        loveDays = 367,
        anniversaryDate = dateDaysAgo(366),
        likesCsv = "flowers_scents,coffee,travel,cinema",
        budgetMaxVnd = 1_500_000L,
        occasionRegion = if (isEnglish) "INTL" else "VN",
      )
    )

    dao.insertOnlineUser(
      OnlineUserEntity(
        uid = "store_user_minh",
        displayName = "Minh",
        email = "minh@inlove.app",
        coupleCode = "INLOVE",
        status = OnlineStatus.SINGLE,
        interestsCsv = "coffee,travel,cinema,flowers_scents",
        avatarUrl = fixtureUri("avatar_minh.png"),
        gender = "MALE",
        birthDate = "15/05/1999",
        age = 27,
        zodiac = if (isEnglish) "Taurus" else "Kim Ngưu",
        isProfileSetup = true,
        isCurrentUser = true,
      )
    )

    val milestones = if (isEnglish) {
      listOf(
        MilestoneEntity(title = "400 Days Together", dateText = dateDaysAhead(33), subtitle = "Romantic rooftop dinner", categoryTag = "LOVE", secondaryTag = "MILESTONE", imageUrl = "", daysRemaining = 33, isImportant = true),
        MilestoneEntity(title = "500 Days Milestone", dateText = dateDaysAhead(133), subtitle = "Weekend getaway together", categoryTag = "LOVE", secondaryTag = "MILESTONE", imageUrl = "", daysRemaining = 133),
        MilestoneEntity(title = "365 Days (1 Year)", dateText = dateDaysAgo(2), subtitle = "First year celebrated", categoryTag = "LOVE", secondaryTag = "MILESTONE", imageUrl = "", daysRemaining = 0, isPast = true, isSaved = true),
      )
    } else {
      listOf(
        MilestoneEntity(title = "Kỷ niệm 400 Ngày Yêu", dateText = dateDaysAhead(33), subtitle = "Bữa tối nến & hoa hồng", categoryTag = "LOVE", secondaryTag = "MILESTONE", imageUrl = "", daysRemaining = 33, isImportant = true),
        MilestoneEntity(title = "Cột mốc 500 Ngày", dateText = dateDaysAhead(133), subtitle = "Chuyến du lịch Đà Lạt", categoryTag = "LOVE", secondaryTag = "MILESTONE", imageUrl = "", daysRemaining = 133),
        MilestoneEntity(title = "Tròn 1 Năm Bên Nhau", dateText = dateDaysAgo(2), subtitle = "Kỷ niệm 365 ngày ngọt ngào", categoryTag = "LOVE", secondaryTag = "MILESTONE", imageUrl = "", daysRemaining = 0, isPast = true, isSaved = true),
      )
    }
    dao.insertMilestones(milestones)

    val anniversaries = if (isEnglish) {
      listOf(
        AnniversaryDateEntity(title = "Christmas Eve Date", dateText = "24/12/2026", daysRemaining = 20),
        AnniversaryDateEntity(title = "Valentine's Day (14/2)", dateText = "14/02/2027", daysRemaining = 72),
        AnniversaryDateEntity(title = "Linh's Birthday", dateText = "20/08/2027", daysRemaining = 259),
      )
    } else {
      listOf(
        AnniversaryDateEntity(title = "Đêm Giáng Sinh Hẹn Hò", dateText = "24/12/2026", daysRemaining = 20),
        AnniversaryDateEntity(title = "Lễ Tình Nhân (14/2)", dateText = "14/02/2027", daysRemaining = 72),
        AnniversaryDateEntity(title = "Sinh nhật Linh", dateText = "20/08/2027", daysRemaining = 259),
      )
    }
    dao.insertAnniversaryDates(anniversaries)

    val memories = if (isEnglish) {
      listOf(
        SharedMemoryEntity(title = "Sunset Beach Walk", dateText = "12/08/2026", note = "Golden hour by the waves", photoUri = fixtureUri("mem_01.jpg"), location = "Phu Quoc", isFavorite = true),
        SharedMemoryEntity(title = "Sunday Coffee Date", dateText = "03/09/2026", note = "Iced matcha & warm talks", photoUri = fixtureUri("mem_02.jpg"), location = "Saigon", isFavorite = true),
        SharedMemoryEntity(title = "Spring Blossom Park", dateText = "22/09/2026", note = "Afternoon picnic", photoUri = fixtureUri("mem_03.jpg"), location = "Hanoi", isFavorite = false),
        SharedMemoryEntity(title = "Lantern Night", dateText = "15/10/2026", note = "Wishing under warm lights", photoUri = fixtureUri("mem_04.jpg"), location = "Hoi An", isFavorite = true),
        SharedMemoryEntity(title = "1-Year Cake", dateText = "02/12/2026", note = "365 days & forever", photoUri = fixtureUri("mem_05.jpg"), location = "Home", isFavorite = false),
        SharedMemoryEntity(title = "Cloudy Pine Hill", dateText = "20/11/2026", note = "First mountain trip", photoUri = fixtureUri("mem_06.jpg"), location = "Da Lat", isFavorite = false),
      )
    } else {
      listOf(
        SharedMemoryEntity(title = "Hoàng hôn biển xanh", dateText = "12/08/2026", note = "Chiều dạo biển cùng nhau", photoUri = fixtureUri("mem_01.jpg"), location = "Phú Quốc", isFavorite = true),
        SharedMemoryEntity(title = "Cà phê sáng cuối tuần", dateText = "03/09/2026", note = "Matcha đá & chuyện trò", photoUri = fixtureUri("mem_02.jpg"), location = "Sài Gòn", isFavorite = true),
        SharedMemoryEntity(title = "Dã ngoại vườn hoa", dateText = "22/09/2026", note = "Nắng nhẹ và nụ cười", photoUri = fixtureUri("mem_03.jpg"), location = "Hà Nội", isFavorite = false),
        SharedMemoryEntity(title = "Đêm thả đèn hoa đăng", dateText = "15/10/2026", note = "Ước nguyện bên phố cổ", photoUri = fixtureUri("mem_04.jpg"), location = "Hội An", isFavorite = true),
        SharedMemoryEntity(title = "Bánh kỷ niệm 1 năm", dateText = "02/12/2026", note = "Tròn 365 ngày yêu", photoUri = fixtureUri("mem_05.jpg"), location = "Tại nhà", isFavorite = false),
        SharedMemoryEntity(title = "Săn mây đồi thông", dateText = "20/11/2026", note = "Chuyến đi đầu tiên", photoUri = fixtureUri("mem_06.jpg"), location = "Đà Lạt", isFavorite = false),
      )
    }
    dao.insertSharedMemories(memories)

    val checklist = if (isEnglish) {
      listOf(
        ChecklistItemEntity(text = "Reserve window table for dinner", isCompleted = true),
        ChecklistItemEntity(text = "Order pastel rose bouquet", isCompleted = true),
        ChecklistItemEntity(text = "Write handwritten anniversary card", isCompleted = false),
      )
    } else {
      listOf(
        ChecklistItemEntity(text = "Đặt bàn cạnh cửa sổ cho buổi tối", isCompleted = true),
        ChecklistItemEntity(text = "Đặt bó hoa hồng pastel đúng gu", isCompleted = true),
        ChecklistItemEntity(text = "Viết thiệp tay kỷ niệm 1 năm", isCompleted = false),
      )
    }
    dao.insertChecklistItems(checklist)

    AppServiceLocator.partnerDossierRepository.save(
      PartnerDossier(
        scopeId = "guest",
        nickname = if (isEnglish) "Linh" else "Bé Linh",
        loveLanguages = setOf(LoveLanguage.WORDS_OF_AFFIRMATION, LoveLanguage.QUALITY_TIME),
        interestCategories = setOf("flowers_scents", "coffee", "travel", "cinema"),
        freeformLikes = if (isEnglish) "Jasmine scent, matcha latte, silver jewelry" else "Hương hoa nhài, matcha latte, trang sức bạc",
        sizes = PartnerSizes(
          shirtSize = "M",
          pantsOrDressSize = "S",
          shoeSize = "37",
          ringSize = "12",
          favoriteColors = if (isEnglish) listOf("Pastel Pink", "Cream") else listOf("Hồng Pastel", "Kem"),
          favoriteScents = if (isEnglish) listOf("Jasmine & Vanilla") else listOf("Hoa nhài & Vani"),
        ),
        foodAndCare = PartnerFoodAndCare(
          favoriteFoods = if (isEnglish) listOf("Thai Hotpot", "Tiramisu") else listOf("Lẩu Thái", "Tiramisu"),
          goToDrinks = "Matcha Latte",
          allergies = if (isEnglish) listOf("Shellfish") else listOf("Hải sản có vỏ"),
          dislikesOrTaboos = if (isEnglish) listOf("Overly spicy food") else listOf("Đồ quá cay"),
        ),
        secretSurpriseNotes = listOf(
          SecretHintNote(
            id = "hint_1",
            note = if (isEnglish) "Mentioned liking a minimalist silver bracelet" else "Từng khen vòng tay bạc tối giản rất xinh",
            occasionHint = if (isEnglish) "Anniversary" else "Kỷ niệm",
            estimatedPriceVnd = 850_000L,
          ),
          SecretHintNote(
            id = "hint_2",
            note = if (isEnglish) "Wants a weekend glamping trip in Da Lat" else "Muốn đi glamping cuối tuần ở Đà Lạt",
            occasionHint = if (isEnglish) "Birthday" else "Sinh nhật",
            estimatedPriceVnd = 1_500_000L,
          ),
        ),
        budgetMaxVnd = 1_500_000L,
        occasionRegion = if (isEnglish) "INTL" else "VN",
        updatedAtEpochMs = System.currentTimeMillis(),
      )
    )
  }

  private companion object {
    const val SCREENSHOT_DIR = "src/test/screenshots/store_raw"
    const val FIXTURE_DIR = "src/test/resources/store_fixtures"
    const val WAIT_MS = 5_000L
  }
}
