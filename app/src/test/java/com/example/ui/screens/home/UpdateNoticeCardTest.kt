package com.example.ui.screens.home

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.ui.theme.MyApplicationTheme
import com.example.update.UpdateNoticeStore
import com.example.update.UpdateNoticeViewModel
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class UpdateNoticeCardTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var store: UpdateNoticeStore
  private val launched = mutableListOf<String>()

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    context.getSharedPreferences("update_notice", Context.MODE_PRIVATE).edit().clear().commit()
    store = UpdateNoticeStore(context)
  }

  // storeVersion 5 > installed 1 (and >= NOTICE_MIN) makes the notice visible; no fetch runs because onResume is never called.
  private fun show(
    visible: Boolean = true,
    isEnglish: Boolean = true,
    launchResult: (String) -> Boolean = { true },
  ): UpdateNoticeViewModel {
    if (visible) store.setStoreVersion(5)
    val vm = UpdateNoticeViewModel(store, 1, { null }, { 0L })
    composeTestRule.setContent {
      MyApplicationTheme {
        UpdateNoticeCard(isEnglish, vm) { url -> launched += url; launchResult(url) }
      }
    }
    return vm
  }

  @Test
  fun `visible notice shows the card and both buttons`() {
    show()

    composeTestRule.onNodeWithTag("update_notice_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("update_notice_open").assertIsDisplayed()
    composeTestRule.onNodeWithTag("update_notice_close").assertIsDisplayed()
  }

  @Test
  fun `hidden notice renders nothing`() {
    show(visible = false)

    composeTestRule.onNodeWithTag("update_notice_card").assertDoesNotExist()
  }

  @Test
  fun `close hides the card and records the dismissal`() {
    val vm = show()

    composeTestRule.onNodeWithTag("update_notice_close").performClick()

    composeTestRule.onNodeWithTag("update_notice_card").assertDoesNotExist()
    assertFalse(vm.visible.value)
    assertEquals(com.example.update.NOTICE_MIN, store.dismissedFor())
  }

  @Test
  fun `open launches the market url once`() {
    show()

    composeTestRule.onNodeWithTag("update_notice_open").performClick()

    assertEquals(listOf("market://details?id=${context.packageName}"), launched)
  }

  @Test
  fun `open falls back to the web url when market fails`() {
    show(launchResult = { !it.startsWith("market://") })

    composeTestRule.onNodeWithTag("update_notice_open").performClick()

    assertEquals(
      listOf(
        "market://details?id=${context.packageName}",
        "https://play.google.com/store/apps/details?id=${context.packageName}",
      ),
      launched,
    )
  }

  @Test
  fun `english copy renders verbatim`() {
    show(isEnglish = true)

    composeTestRule.onNodeWithText("A new version of InLove: Kỷ Niệm Đôi is out. Update to get the latest version.").assertIsDisplayed()
    composeTestRule.onNodeWithText("Update").assertIsDisplayed()
    composeTestRule.onNodeWithText("Close").assertIsDisplayed()
  }

  @Test
  fun `vietnamese copy renders verbatim`() {
    show(isEnglish = false)

    composeTestRule.onNodeWithText("Đã có bản mới của InLove: Kỷ Niệm Đôi. Cập nhật để dùng bản mới nhất.").assertIsDisplayed()
    composeTestRule.onNodeWithText("Cập nhật").assertIsDisplayed()
    composeTestRule.onNodeWithText("Đóng").assertIsDisplayed()
  }
}
