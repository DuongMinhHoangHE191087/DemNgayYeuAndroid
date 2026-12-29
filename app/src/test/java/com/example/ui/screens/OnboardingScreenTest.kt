package com.example.ui.screens

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AppDatabase
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.InLoveViewModel
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class OnboardingScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var db: AppDatabase
    private val viewModelStore = ViewModelStore()
    private lateinit var viewModel: InLoveViewModel
    private lateinit var previousLocale: Locale

    @Before
    fun setUp() {
        previousLocale = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("vi"))
        val context = ApplicationProvider.getApplicationContext<Application>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        injectDatabase(db)
        viewModel = ViewModelProvider(
            viewModelStore,
            ViewModelProvider.AndroidViewModelFactory.getInstance(context)
        )[InLoveViewModel::class.java]
    }

    @After
    fun tearDown() {
        Locale.setDefault(previousLocale)
        viewModelStore.clear()
        injectDatabase(null)
        db.close()
    }

    private fun injectDatabase(value: AppDatabase?) {
        val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
        field.isAccessible = true
        field.set(null, value)
    }

    @Test
    fun `capture onboarding welcome screen and language switch`() {
        composeTestRule.setContent {
            MyApplicationTheme {
                OnboardingScreen(
                    viewModel = viewModel,
                    onFinishOnboarding = {}
                )
            }
        }

        // Chụp ảnh màn hình bước 1 mặc định (Tiếng Việt)
        composeTestRule.onNodeWithText("Chào Mừng Bạn Đến Với InLove").assertExists()
        composeTestRule.onRoot().captureRoboImage("onboarding_step1_vi.png")

        // Chuyển sang Tiếng Anh
        composeTestRule.onNodeWithText("English 🇬🇧").performClick()
        composeTestRule.waitForIdle()

        // Chụp ảnh sau khi đổi ngôn ngữ
        composeTestRule.onNodeWithText("Welcome to InLove").assertExists()
        composeTestRule.onRoot().captureRoboImage("onboarding_step1_en.png")
        
        // Bấm tiếp tục chuyển sang bước 2 (Counter setup)
        composeTestRule.onNodeWithText("Continue").performClick()
        composeTestRule.waitForIdle()
        
        // Chụp ảnh bước 2
        composeTestRule.onRoot().captureRoboImage("onboarding_step2_counter.png")
    }
}
